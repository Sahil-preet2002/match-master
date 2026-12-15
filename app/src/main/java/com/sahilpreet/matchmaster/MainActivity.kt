package com.sahilpreet.matchmaster

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.view.WindowInsets
import android.view.MotionEvent
import android.view.View
import kotlin.math.*
import kotlin.random.Random

class MainActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.statusBarColor=Color.rgb(13,18,37)
  window.navigationBarColor=Color.rgb(13,18,37)
  window.decorView.systemUiVisibility=0
  setContentView(GameView(this))
 }
}
private data class Puzzle(val start:IntArray,val answer:IntArray,val equation:String,val title:String,val hint:String,val difficulty:String,val hintFrom:Int,val hintTo:Int)
private class GameView(ctx:Context):View(ctx) {
 private val prefs=ctx.getSharedPreferences("match_master_progress",0)
 private var unlocked=prefs.getInt("unlocked",1).coerceAtLeast(1)
 private var coins=prefs.getInt("coins",120)
 private var totalStars=prefs.getInt("totalStars",0)
 private var earnedStars=0
 private var levelReward=0
 private var level=prefs.getInt("level",1).coerceAtLeast(1)
 private var screen=0 // home, play, map
 private var modal=0 // pause, settings, win
 private var soundOn=prefs.getBoolean("sound",true)
 private var current=IntArray(3)
 private var selected=-1
 private var moves=0
 private var won=false
 private var hintVisible=false
 private var hintFrom=-1
 private var hintTo=-1
 private var hintMessage="Tap HINT to reveal the next move."
 private var started=0L
 private var elapsed=0L
 private lateinit var puzzle:Puzzle
 private val tone=ToneGenerator(AudioManager.STREAM_MUSIC,42)
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 private val navy=Color.rgb(239,243,255)
 private val muted=Color.rgb(151,164,198)
 private val blue=Color.rgb(86,135,255)
 private val purple=Color.rgb(155,105,255)
 private val pink=Color.rgb(255,105,151)
 private val yellow=Color.rgb(255,197,74)
 private val mint=Color.rgb(63,220,184)
 private val paper=Color.rgb(31,40,68)
 private val surface=Color.rgb(31,40,68)
 private val bg=Color.rgb(13,18,37)
 private val wood=Color.rgb(255,164,73)
 private val red=Color.rgb(255,91,112)
 private val grey=Color.rgb(55,67,101)
 private val masks=intArrayOf(63,6,91,79,102,109,125,7,127,111)
 private val seg=arrayOf(
  floatArrayOf(.18f,0f,.82f,0f),floatArrayOf(.88f,.08f,.88f,.46f),
  floatArrayOf(.88f,.54f,.88f,.92f),floatArrayOf(.18f,1f,.82f,1f),
  floatArrayOf(.12f,.54f,.12f,.92f),floatArrayOf(.12f,.08f,.12f,.46f),
  floatArrayOf(.18f,.5f,.82f,.5f))
 private val hit=mutableMapOf<String,RectF>()
 private var density=1f
 private var topInset=0f
 private var bottomInset=0f
 private var W=0f;private var H=0f
 private var mapStart=1
 private var touchDownY=0f
 private var digitW=0f;private var digitH=0f;private var digitY=0f;private var digitXs=FloatArray(3)
 private var homeRect=RectF();private var pauseRect=RectF();private var soundRect=RectF()
 private var hintRect=RectF();private var resetRect=RectF();private var nextRect=RectF()
 private var playRect=RectF();private var mapRect=RectF();private var settingsRect=RectF()
 init {
  puzzle=generate(level);current=puzzle.start.copyOf();started=SystemClock.elapsedRealtime()
  setOnApplyWindowInsetsListener { _,insets ->
   if(Build.VERSION.SDK_INT>=30){val bars=insets.getInsets(WindowInsets.Type.systemBars());topInset=bars.top.toFloat();bottomInset=bars.bottom.toFloat()}
   else {@Suppress("DEPRECATION") val top=insets.systemWindowInsetTop;@Suppress("DEPRECATION") val bottom=insets.systemWindowInsetBottom;topInset=top.toFloat();bottomInset=bottom.toFloat()}
   invalidate();insets
  }
 }
 private fun generate(n:Int):Puzzle {
  val all=mutableListOf<Pair<IntArray,String>>()
  for(a in 0..9) for(b in 0..9) {
   val c=a+b
   if(c<=9) all.add(Pair(intArrayOf(a,b,c),"+"))
   val d=a-b
   if(d in 0..9) all.add(Pair(intArrayOf(a,b,d),"-"))
  }
  val r=Random(n*7919+104729)
  repeat(500) {
   val item=all[r.nextInt(all.size)]
   val solved=item.first
   val sm=solved.map{masks[it]}.toIntArray()
   val donors=(0..2).shuffled(r);val receivers=(0..2).shuffled(r)
   for(from in donors) for(to in receivers) if(from!=to) {
    val fs=(0..6).filter{sm[from] and (1 shl it)!=0}.shuffled(r)
    val ts=(0..6).filter{sm[to] and (1 shl it)==0}.shuffled(r)
    for(f in fs) for(t in ts) {
     val initial=sm.copyOf()
     initial[from]=initial[from] and (1 shl f).inv()
     initial[to]=initial[to] or (1 shl t)
     val a=masks.indexOf(initial[0]);val b=masks.indexOf(initial[1]);val c=masks.indexOf(initial[2])
     if(a>=0&&b>=0&&c>=0) {
      val lhs=if(item.second=="+")a+b else a-b
      if(lhs!=c) {
       val eq="$a ${item.second} $b = $c"
       val difficulty=when {n<6->"STARTER";n<16->"TRICKY";n<36->"TOUGH";n<76->"EXPERT";else->"MASTER"}
       val title=when(n%5){0->"One clever move";1->"Think outside the box";2->"Matchstick mystery";3->"The brain teaser";else->"Make it add up"}
       val hint="Move the highlighted match to the highlighted empty slot."
       return Puzzle(initial,sm,eq,title,hint,difficulty,to*7+t,from*7+f)
      }
     }
    }
   }
  }
  // Guaranteed valid fallback: 1 + 1 = 3 -> 1 + 1 = 2
  return Puzzle(intArrayOf(masks[1],masks[1],masks[3]),intArrayOf(masks[1],masks[1],masks[2]),"1 + 1 = 3","One clever move","Move the highlighted match to the highlighted empty slot.","STARTER",16,18)
 }
 private fun load(n:Int=level) {
  level=n.coerceAtLeast(1);puzzle=generate(level);current=puzzle.start.copyOf()
  selected=-1;moves=0;won=false;hintVisible=false;hintFrom=-1;hintTo=-1;hintMessage="Tap HINT to reveal the next move.";elapsed=0;started=SystemClock.elapsedRealtime()
  prefs.edit().putInt("level",level).apply();invalidate()
 }
 override fun onDraw(canvas:Canvas) {
  super.onDraw(canvas);density=resources.displayMetrics.density
  canvas.save();canvas.translate(0f,topInset);canvas.scale(density,density);W=width/density;H=(height-topInset-bottomInset)/density
  if(screen==1&&modal==0&&!won){elapsed=SystemClock.elapsedRealtime()-started;postInvalidateDelayed(1000)}
  hit.clear();canvas.drawColor(bg);drawBackdrop(canvas)
  when(screen){0->drawHome(canvas);1->drawGame(canvas);2->drawMap(canvas)}
  if(modal!=0)drawModal(canvas)
  canvas.restore()
 }
 private fun drawBackdrop(c:Canvas) {
  p.style=Paint.Style.FILL
  p.color=0x223e78ff;c.drawCircle(W-4f,145f,112f,p)
  p.color=0x1e9a5cff;c.drawCircle(8f,H*.68f,120f,p)
  p.color=0x1cfa5c98;c.drawCircle(W-10f,H*.84f,82f,p)
  p.color=0x18ffffff;c.drawCircle(W*.48f,H*.48f,3f,p)
  p.color=0x22ffffff;c.drawCircle(W*.18f,H*.22f,2f,p)
 }
 private fun text(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,bold:Boolean=false,align:Paint.Align=Paint.Align.LEFT) {
  p.color=color;p.textSize=size;p.typeface=if(bold)Typeface.create("sans-serif-rounded",Typeface.BOLD) else Typeface.create("sans-serif",Typeface.NORMAL);p.textAlign=align;p.style=Paint.Style.FILL;c.drawText(s,x,y,p)
 }
 private fun center(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,bold:Boolean=false)=text(c,s,x,y,size,color,bold,Paint.Align.CENTER)
 private fun round(c:Canvas,r:RectF,color:Int,rad:Float,shadow:Boolean=false) {
  p.style=Paint.Style.FILL;p.color=color
  if(shadow){p.setShadowLayer(12f,0f,5f,0x180e214e);c.drawRoundRect(r,rad,rad,p);p.clearShadowLayer()}else c.drawRoundRect(r,rad,rad,p)
 }
 private fun gradient(c:Canvas,r:RectF,a:Int,b:Int,rad:Float) {
  p.shader=LinearGradient(r.left,r.top,r.right,r.bottom,a,b,Shader.TileMode.CLAMP);c.drawRoundRect(r,rad,rad,p);p.shader=null
 }
 private fun pill(c:Canvas,r:RectF,s:String,color:Int,tc:Int) {round(c,r,color,r.height()/2);center(c,s,r.centerX(),r.centerY()+4,11f,tc,true)}
 private fun button(c:Canvas,r:RectF,s:String,color:Int,tc:Int=Color.WHITE) {
  val light=Color.rgb(min(255,Color.red(color)+22),min(255,Color.green(color)+22),min(255,Color.blue(color)+22))
  p.shader=LinearGradient(r.left,r.top,r.right,r.bottom,light,color,Shader.TileMode.CLAMP);p.style=Paint.Style.FILL
  p.setShadowLayer(9f,0f,4f,0x1b27345f);c.drawRoundRect(r,15f,15f,p);p.clearShadowLayer();p.shader=null
  p.color=0x55ffffff;p.style=Paint.Style.STROKE;p.strokeWidth=1f;c.drawRoundRect(r,15f,15f,p);p.style=Paint.Style.FILL
  center(c,s,r.centerX(),r.centerY()+4.5f,12f,tc,true)
 }
 private fun iconButton(c:Canvas,r:RectF,name:String,color:Int=paper) {
  round(c,r,color,14f,true);val x=r.centerX();val y=r.centerY()
  p.color=navy;p.strokeWidth=2.2f;p.strokeCap=Paint.Cap.ROUND;p.style=Paint.Style.STROKE
  when(name) {
   "home"->{val path=Path().apply{moveTo(x-9,y);lineTo(x,y-8);lineTo(x+9,y);lineTo(x+6,y);lineTo(x+6,y+9);lineTo(x+1,y+9);lineTo(x+1,y+3);lineTo(x-3,y+3);lineTo(x-3,y+9);lineTo(x-6,y+9);lineTo(x-6,y);close()};p.style=Paint.Style.FILL;c.drawPath(path,p)}
   "pause"->{c.drawRoundRect(x-6,y-8,x-2,y+8,2f,2f,p);c.drawRoundRect(x+2,y-8,x+6,y+8,2f,2f,p)}
   "back"->{c.drawLine(x+7,y,x-7,y,p);c.drawLine(x-7,y,x,y-7,p);c.drawLine(x-7,y,x,y+7,p)}
   "gear"->{c.drawCircle(x,y,7f,p);c.drawCircle(x,y,2.5f,p);for(i in 0..7){val a=i*PI/4;c.drawLine(x+8*cos(a).toFloat(),y+8*sin(a).toFloat(),x+11*cos(a).toFloat(),y+11*sin(a).toFloat(),p)}}
   "sound"->{c.drawRect(x-9,y-4,x-5,y+4,p);c.drawLine(x-5,y-4,x+1,y-9,p);c.drawLine(x+1,y-9,x+1,y+9,p);c.drawArc(x-4,y-10,x+13,y+10,-55f,110f,false,p)}
   "mute"->{c.drawRect(x-9,y-4,x-5,y+4,p);c.drawLine(x-5,y-4,x+1,y-9,p);c.drawLine(x+1,y-9,x+1,y+9,p);c.drawLine(x+5,y-5,x+12,y+5,p);c.drawLine(x+12,y-5,x+5,y+5,p)}
   "bulb"->{c.drawOval(x-7,y-10,x+7,y+5,p);c.drawLine(x-4,y+7,x+4,y+7,p);c.drawLine(x-3,y+10,x+3,y+10,p)}
   "restart"->{c.drawArc(x-9,y-9,x+9,y+9,-60f,290f,false,p);c.drawLine(x+7,y-9,x+10,y-1,p)}
  }
  p.style=Paint.Style.FILL
 }
 private fun brand(c:Canvas) {
  text(c,"MATCH",22f,34f,18f,navy,true);text(c,"MASTER",78f,34f,18f,mint,true)
  text(c,"THE MATCHSTICK PUZZLE LAB",23f,49f,7f,muted,true)
 }
 private fun drawHome(c:Canvas) {
  brand(c);val coin=RectF(W-105f,15f,W-17f,47f);pill(c,coin,"✦  $coins",0xff3a3150.toInt(),yellow)
  settingsRect=RectF(W-53f,59f,W-15f,99f);iconButton(c,settingsRect,"gear",surface)
  // bright illustrated hero panel
  val hero=RectF(16f,H*.14f,W-16f,H*.48f);gradient(c,hero,0xff315dcb.toInt(),0xff873ed0.toInt(),29f)
  pill(c,RectF(hero.left+18,hero.top+18,hero.left+105,hero.top+40),"DAILY QUEST",0x44ffffff,Color.WHITE)
  center(c,"READY FOR A BRAIN BOOST?",W/2,hero.top+63,11f,Color.WHITE,true)
  drawHeroMatches(c,W/2,hero.top+126)
  center(c,"MATCH  •  THINK  •  WIN",W/2,hero.bottom-48,20f,Color.WHITE,true)
  center(c,"Solve it. Earn stars. Unlock the next stage.",W/2,hero.bottom-26,10f,0xffeeeaff.toInt())
  val resume=RectF(28f,hero.bottom+18f,W-28f,hero.bottom+68f);button(c,resume,"▶   CONTINUE  •  LEVEL $level",mint,0xff102b38.toInt());playRect=resume
  val map=RectF(28f,resume.bottom+12f,W-28f,resume.bottom+58f);button(c,map,"EXPLORE LEVEL MAP",surface,navy);mapRect=map
  val statsY=map.bottom+23f
  val stats=RectF(25f,statsY,W-25f,statsY+68f);round(c,stats,surface,19f,true)
  center(c,"CURRENT LEVEL",W*.25f,statsY+24,9f,muted,true);center(c,level.toString(),W*.25f,statsY+51,21f,navy,true)
  center(c,"TOTAL STARS",W*.75f,statsY+24,9f,muted,true);center(c,"★  $totalStars",W*.75f,statsY+51,21f,yellow,true)
  center(c,"OFFLINE  •  ENDLESS LEVELS  •  YOUR BEST SCORE",W/2,H-24,8f,muted,true)
 }
 private fun drawHeroMatches(c:Canvas,cx:Float,cy:Float) {
  val coords=listOf(-50f to -8f,-24f to -27f,3f to -7f,29f to -28f,52f to -8f)
  coords.forEachIndexed{i,pt->p.color=0x553a2d72;c.drawRoundRect(cx+pt.first-2,cy+pt.second+3,cx+pt.first+22,cy+pt.second+9,4f,4f,p);p.color=if(i%2==0)yellow else Color.rgb(255,226,190);c.drawRoundRect(cx+pt.first,cy+pt.second,cx+pt.first+24,cy+pt.second+5,3f,3f,p);p.color=red;c.drawCircle(cx+pt.first+2,cy+pt.second+2,3f,p)}
 }
 private fun drawGame(c:Canvas) {
  brand(c)
  homeRect=RectF(17f,59f,53f,95f);iconButton(c,homeRect,"home")
  pauseRect=RectF(W-53f,59f,W-17f,95f);iconButton(c,pauseRect,"pause")
  val coin=RectF(W/2-44,62f,W/2+44,92f);pill(c,coin,"✦  $coins",0xff3a3150.toInt(),yellow)
  val progress=RectF(18f,108f,W-18f,116f);round(c,progress,grey,5f)
  val chapterProgress=((level-1)%10)/10f
  if(chapterProgress>0f)round(c,RectF(progress.left,progress.top,progress.left+progress.width()*chapterProgress,progress.bottom),mint,5f)
  text(c,"WORLD ${((level-1)/10)+1}",19f,133f,8f,muted,true)
  text(c,"${(level-1)%10}/10",W-19f,133f,8f,muted,true,Paint.Align.RIGHT)
  center(c,"LEVEL $level",W/2,155f,18f,navy,true)
  val tag=RectF(W/2-43,164f,W/2+43,187f);pill(c,tag,puzzle.difficulty,0xff352c59.toInt(),0xffc3a7ff.toInt())
  val boardTop=max(202f,H*.235f);val boardH=min(310f,H*.40f)
  val board=RectF(13f,boardTop,W-13f,boardTop+boardH)
  round(c,board,surface,27f,true)
  gradient(c,RectF(board.left,board.top,board.right,board.top+7f),purple,mint,5f)
  pill(c,RectF(board.left+17f,board.top+17f,board.left+112f,board.top+40f),"MATCH LAB",0xff26385b.toInt(),mint)
  center(c,puzzle.title,W/2,board.top+66f,19f,navy,true)
  center(c,"MOVE ONE MATCHSTICK TO MAKE IT TRUE",W/2,board.top+87f,8f,muted,true)
  digitW=min(W*.19f,76f);digitH=digitW*1.5f;digitY=board.top+119f
  digitXs=floatArrayOf(W*.17f-digitW/2,W*.50f-digitW/2,W*.83f-digitW/2)
  for(i in 0..2)drawDigit(c,digitXs[i],digitY,digitW,digitH,current[i],i)
  center(c,if(puzzle.equation.contains("+"))"+" else "−",W*.335f,digitY+digitH*.58f,27f,blue,true)
  center(c,"=",W*.665f,digitY+digitH*.58f,27f,blue,true)
  center(c,"SELECT A MATCH  →  PLACE IT IN AN EMPTY SLOT",W/2,board.bottom-18f,7.5f,mint,true)
  val statsY=board.bottom+12f;val stat=RectF(17f,statsY,W-17f,statsY+61f);round(c,stat,surface,19f,true)
  text(c,"MOVES",31f,statsY+21f,8f,muted,true);text(c,moves.toString(),31f,statsY+45f,18f,navy,true)
  center(c,"TIME",W/2,statsY+21f,8f,muted,true);center(c,formatTime(elapsed),W/2,statsY+45f,17f,navy,true)
  soundRect=RectF(W-57f,statsY+10f,W-23f,statsY+46f);iconButton(c,soundRect,if(soundOn)"sound" else "mute",0xff283553.toInt())
  val actionY=stat.bottom+12f
  hintRect=RectF(19f,actionY, W/2-5f,actionY+42f);resetRect=RectF(W/2+5f,actionY,W-19f,actionY+42f)
  button(c,hintRect,"✦  HINT  ·  10",0xfff4b942.toInt(),0xff3a2605.toInt())
  button(c,resetRect,"↻  RESTART",0xff293553.toInt(),navy)
  center(c,if(hintVisible)hintMessage else "Spend 10 coins to reveal the next move.",W/2,actionY+60f,8.5f,0xffb8a0ff.toInt())
  if(won){nextRect=RectF(24f,actionY+52f,W-24f,actionY+99f);button(c,nextRect,"NEXT LEVEL  ›",mint)}
 }
 private fun drawDigit(c:Canvas,x:Float,y:Float,dw:Float,dh:Float,mask:Int,d:Int) {
  for(s in 0..6) {
   val a=seg[s];val active=mask and (1 shl s)!=0
   val x1=x+a[0]*dw;val y1=y+a[1]*dh;val x2=x+a[2]*dw;val y2=y+a[3]*dh
   p.color=if(active){if(selected==d*7+s)0xff68e6ff.toInt() else if(hintVisible&&d*7+s==hintFrom)yellow else wood}else if(hintVisible&&d*7+s==hintTo)mint else 0xff46516d.toInt()
   p.strokeWidth=if(active)dw*.085f else dw*.052f;p.strokeCap=Paint.Cap.ROUND
   c.drawLine(x1,y1,x2,y2,p)
   if(active){p.color=red;c.drawCircle(x1,y1,dw*.035f,p);c.drawCircle(x2,y2,dw*.035f,p)}
  }
 }
 private fun drawMap(c:Canvas) {
  brand(c);homeRect=RectF(17f,59f,53f,95f);iconButton(c,homeRect,"back")
  center(c,"WORLD MAP",W/2,83f,17f,navy,true)
  center(c,"SWIPE UP OR DOWN TO EXPLORE THE PATH",W/2,103f,8f,muted)
  val world=RectF(19f,113f,W-19f,121f);round(c,world,grey,4f)
  val worldFill=((unlocked-1)%10)/10f
  if(worldFill>0f)round(c,RectF(world.left,world.top,world.left+world.width()*worldFill,world.bottom),mint,4f)
  val start=145f;val gap=76f;val node=23f
  
  val first=mapStart.coerceAtLeast(1)
  val maxRows=8
  for(offset in 0 until maxRows) {
   val i=first+offset;val row=offset;val x=W/2+sin(row*1.15).toFloat()*min(105f,W*.29f);val y=start+row*gap
   if(y<120f||y>H-55f)continue
   val color=when{ i<unlocked->mint;i==unlocked->purple;else->0xff3b4666.toInt()}
   if(offset<maxRows-1){val nx=W/2+sin((row+1)*1.15).toFloat()*min(105f,W*.29f);val ny=y+gap; p.color=0xffd6dcec.toInt();p.strokeWidth=5f;p.pathEffect=DashPathEffect(floatArrayOf(5f,7f),0f);c.drawLine(x,y,nx,ny,p);p.pathEffect=null}
   p.color=0x663f4d76.toInt();c.drawCircle(x,y,node+6,p);p.color=surface;c.drawCircle(x,y,node,p)
   p.color=color;c.drawCircle(x,y,node-5,p)
   center(c,if(i<unlocked)"★" else if(i==unlocked)i.toString() else "🔒",x,y+5,if(i<unlocked)15f else 12f,if(i<unlocked)yellow else navy,true)
   hit["level$i"]=RectF(x-node-8,y-node-8,x+node+8,y+node+8)
  }
  val foot=RectF(18f,H-52f,W-18f,H-16f);round(c,foot,Color.WHITE,15f);center(c,"LEVELS $first – ${first+maxRows-1}   •   INFINITE CHALLENGES",W/2,H-29f,9f,blue,true)
 }
 private fun drawModal(c:Canvas) {
  p.color=0x990f1735.toInt();c.drawRect(0f,0f,W,H,p)
  val h=if(modal==2)245f else if(modal==3)300f else 275f;val r=RectF(22f,H/2-h/2,W-22f,H/2+h/2);round(c,r,surface,27f,true)
  p.color=0xff566b9c.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=1f;c.drawRoundRect(r,27f,27f,p);p.style=Paint.Style.FILL
  center(c,when(modal){1->"PAUSED";2->"SETTINGS";else->"LEVEL COMPLETE!"},W/2,r.top+43f,20f,navy,true)
  if(modal==3){center(c,"★  ".repeat(earnedStars).trim(),W/2,r.top+83f,28f,yellow,true);center(c,"LEVEL $level CLEARED!",W/2,r.top+112f,13f,mint,true);center(c,"+$levelReward COINS   •   +$earnedStars STARS",W/2,r.top+137f,10f,yellow,true);center(c,"Moves: $moves     Time: ${formatTime(elapsed)}",W/2,r.top+157f,9f,muted)}
  val labels=when(modal){1->listOf("RESUME","RESTART","LEVEL MAP");2->listOf(if(soundOn)"SOUND  ON" else "SOUND  OFF","DONE");else->listOf("NEXT LEVEL","LEVEL MAP")}
  labels.forEachIndexed{i,s->val b=RectF(r.left+22,r.top+(if(modal==3)190f else 65f)+i*48,r.right-22,r.top+(if(modal==3)166f else 106f)+i*48);button(c,b,s,if(i==0)mint else 0xff293553.toInt(),if(i==0) 0xff102b38.toInt() else navy);hit["modal$i"]=b}
 }
 private fun formatTime(ms:Long):String {val s=(ms/1000).toInt();return "%02d:%02d".format(s/60,s%60)}
 private fun beep(ok:Boolean){if(soundOn)tone.startTone(if(ok)ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK,100)}
 private fun finishMove(from:Int,to:Int) {
  val a=from/7;val b=from%7;val d=to/7;val s=to%7
  current[a]=current[a] and (1 shl b).inv();current[d]=current[d] or (1 shl s);selected=-1;hintVisible=false;hintFrom=-1;hintTo=-1;hintMessage="Tap HINT to reveal the next move.";moves++
  if(current.contentEquals(puzzle.answer)) {
   won=true;elapsed=SystemClock.elapsedRealtime()-started
   earnedStars=when {moves==1->3;moves<=3->2;else->1}
   val previousStars=prefs.getInt("stars_$level",0)
   levelReward=if(previousStars==0)20+earnedStars*5 else 0
   totalStars+=maxOf(0,earnedStars-previousStars)
   coins+=levelReward
   unlocked=maxOf(unlocked,level+1)
   prefs.edit().putInt("unlocked",unlocked).putInt("level",unlocked).putInt("coins",coins).putInt("totalStars",totalStars).putInt("stars_$level",maxOf(previousStars,earnedStars)).apply()
   beep(true);modal=3
  } else beep(false)
 }
 override fun onTouchEvent(e:MotionEvent):Boolean {
  if(e.action==MotionEvent.ACTION_DOWN){touchDownY=e.y/density;return true}
  if(e.action!=MotionEvent.ACTION_UP)return true
  val rawY=e.y/density
  val x=e.x/density;val y=rawY-topInset/density
  if(screen==2&&modal==0&&abs(rawY-touchDownY)>34f){mapStart=(mapStart+if(rawY<touchDownY)4 else -4).coerceIn(1,(unlocked+1).coerceAtLeast(1));invalidate();return true}
  if(modal!=0) {
   when(modal) {
    1->when{hit["modal0"]?.contains(x,y)==true->{modal=0;started=SystemClock.elapsedRealtime()-elapsed};hit["modal1"]?.contains(x,y)==true->{modal=0;load()};hit["modal2"]?.contains(x,y)==true->{modal=0;screen=2}}
    2->when{hit["modal0"]?.contains(x,y)==true->{soundOn=!soundOn;prefs.edit().putBoolean("sound",soundOn).apply()};hit["modal1"]?.contains(x,y)==true->{modal=0;started=SystemClock.elapsedRealtime()-elapsed}}
    3->when{hit["modal0"]?.contains(x,y)==true->{modal=0;screen=1;load(level+1)};hit["modal1"]?.contains(x,y)==true->{modal=0;screen=2}}
   }
   invalidate();return true
  }
  when(screen) {
   0->when{playRect.contains(x,y)->{screen=1;load(level)};mapRect.contains(x,y)->{mapStart=(unlocked-3).coerceAtLeast(1);screen=2};settingsRect.contains(x,y)->modal=2}
   1->when{homeRect.contains(x,y)->screen=0;pauseRect.contains(x,y)->{elapsed=SystemClock.elapsedRealtime()-started;modal=1};soundRect.contains(x,y)->{soundOn=!soundOn;prefs.edit().putBoolean("sound",soundOn).apply()};hintRect.contains(x,y)->showHint();resetRect.contains(x,y)->load(level);won&&nextRect.contains(x,y)->load(level+1);!won->tapBoard(x,y)}
   2->{if(homeRect.contains(x,y))screen=0 else hit.forEach{(k,r)->if(k.startsWith("level")&&r.contains(x,y)){val n=k.removePrefix("level").toInt();if(n<=unlocked){screen=1;load(n)}}}}
  }
  invalidate();return true
 }
 private fun showHint() {
  if(coins<10){hintVisible=true;hintMessage="Not enough coins. Complete levels to earn more!";beep(false);invalidate();return}
  coins-=10;prefs.edit().putInt("coins",coins).apply()
  // Find the next removable and missing segment by comparing the live board to the answer.
  var from=-1;var to=-1
  for(d in 0..2) {
   val remove=current[d] and puzzle.answer[d].inv()
   val add=puzzle.answer[d] and current[d].inv()
   if(remove!=0 && from<0) from=d*7+Integer.numberOfTrailingZeros(remove)
   if(add!=0 && to<0) to=d*7+Integer.numberOfTrailingZeros(add)
  }
  if(from<0 || to<0) {coins+=10;prefs.edit().putInt("coins",coins).apply();hintMessage="No hint needed. Your coins were returned.";hintVisible=true;invalidate();return}
  hintFrom=from;hintTo=to;selected=from;hintVisible=true
  val fromDigit=from/7+1;val toDigit=to/7+1
  hintMessage="Move match from digit $fromDigit → empty slot on digit $toDigit."
  beep(true);invalidate()
 }
 private fun tapBoard(x:Float,y:Float) {
  if(y<digitY-22||y>digitY+digitH+22)return
  for(d in 0..2)for(s in 0..6) {
   val a=seg[s];val cx=digitXs[d]+(a[0]+a[2])*.5f*digitW;val cy=digitY+(a[1]+a[3])*.5f*digitH
   if(abs(x-cx)<digitW*.26f&&abs(y-cy)<digitH*.09f) {
    val id=d*7+s;val on=current[d] and (1 shl s)!=0
    if(selected<0&&on)selected=id else if(selected>=0&&!on)finishMove(selected,id) else if(on)selected=id
    return
   }
  }
 }
 override fun onDetachedFromWindow(){tone.release();super.onDetachedFromWindow()}
}
