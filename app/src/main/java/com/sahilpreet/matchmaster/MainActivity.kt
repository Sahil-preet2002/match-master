package com.sahilpreet.matchmaster

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.min
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.statusBarColor=0xfff6f8fd.toInt(); window.navigationBarColor=0xfff6f8fd.toInt()
  window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
  setContentView(GameView(this))
 }
}
private data class Puzzle(val start:String,val answer:String,val title:String,val hint:String,val tier:String)
private class GameView(ctx:Context):View(ctx) {
 private val levels=listOf(
  Puzzle("1+0=7","1+6=7","Warm up","Move one match from the middle digit to make 6.","EASY"),
  Puzzle("1+0=8","1+8=9","Think twice","Move a match from the result to the middle digit.","EASY"),
  Puzzle("1+1=3","1+1=2","Fix the result","Move the lower-right match to the lower-left.","EASY"),
  Puzzle("1+2=2","1+2=3","Read carefully","Change the final digit with one match.","EASY"),
  Puzzle("1+2=4","1+3=4","Change the middle","Move one match on the second digit.","MEDIUM"),
  Puzzle("1+2=8","7+2=9","Two places","Transfer one match from the result to the first digit.","MEDIUM"),
  Puzzle("1+3=6","1+5=6","Spot the gap","Move one match on the middle digit.","MEDIUM"),
  Puzzle("1+4=3","1+4=5","Look closer","Move one match on the final digit.","MEDIUM"),
  Puzzle("1+6=1","1+0=1","A bigger twist","Change the middle digit with one match.","HARD"),
  Puzzle("1+8=7","7+0=7","Double change","Transfer one match from the middle to the first digit.","HARD"),
  Puzzle("2+1=8","2+7=9","Precision","Move one match from the result to the middle digit.","HARD"),
  Puzzle("2+3=4","2+2=4","Subtle move","Change the middle digit.","HARD"),
  Puzzle("2+3=7","2+5=7","Master move","Move one match on the second digit.","EXPERT"),
  Puzzle("2+4=0","2+4=6","Expert eyes","Add one match to the result by moving it.","EXPERT"),
  Puzzle("0-2=8","8-2=6","New operation","Move one match from the result to the first digit.","EXPERT"),
  Puzzle("0-3=6","8-3=5","Final challenge","Transfer one match from the result to the first digit.","EXPERT")
 )
 private val masks=intArrayOf(63,6,91,79,102,109,125,7,127,111)
 private val seg=arrayOf(floatArrayOf(.18f,0f,.82f,0f),floatArrayOf(.88f,.08f,.88f,.46f),floatArrayOf(.88f,.54f,.88f,.92f),floatArrayOf(.18f,1f,.82f,1f),floatArrayOf(.12f,.54f,.12f,.92f),floatArrayOf(.12f,.08f,.12f,.46f),floatArrayOf(.18f,.5f,.82f,.5f))
 private val prefs=ctx.getSharedPreferences("mm_progress",0)
 private var unlocked=prefs.getInt("unlocked",1).coerceIn(1,levels.size)
 private var level=(prefs.getInt("level",1)-1).coerceIn(0,unlocked-1)
 private var screen=0; private var modal=0; private var soundOn=prefs.getBoolean("sound",true)
 private var current=IntArray(3); private var selected=-1; private var moves=0; private var won=false; private var hint=false
 private var started=0L; private var elapsed=0L
 private val tone=ToneGenerator(AudioManager.STREAM_MUSIC,45)
 private val paint=Paint(3)
 private val navy=0xff172342.toInt(); private val blue=0xff3569ed.toInt(); private val pale=0xffe9efff.toInt()
 private val muted=0xff7b849b.toInt(); private val wood=0xffc78a48.toInt(); private val red=0xffc54c50.toInt()
 private val white=-1; private val green=0xff20966a.toInt(); private val bg=0xfff6f8fd.toInt()
 private val hit=mutableMapOf<String,RectF>()
 private var digitW=0f; private var digitH=0f; private var digitY=0f; private var xs=FloatArray(3)
 private var home=RectF();private var pause=RectF();private var sound=RectF();private var hintRect=RectF();private var reset=RectF();private var next=RectF()
 private var play=RectF();private var levelSelect=RectF();private var settings=RectF()
 init { load() }
 override fun onDraw(c:Canvas) {
  c.drawColor(bg);hit.clear()
  when(screen){0->drawHome(c);1->drawGame(c);2->drawLevels(c)}
  if(modal!=0)drawModal(c)
 }
 private fun brand(c:Canvas) { txt(c,"MATCH MASTER",24f,52f,19f,navy,true);txt(c,"MATCHSTICK PUZZLE QUEST",25f,70f,9f,muted,true) }
 private fun drawHome(c:Canvas) {
  val w=width.toFloat();val h=height.toFloat();brand(c)
  settings=RectF(w-80f,25f,w-24f,81f);icon(c,settings,"settings")
  pill(c,RectF(w-190f,92f,w-24f,128f),"★  "+unlocked+"/"+levels.size,pale,blue)
  val r=RectF(22f,h*.22f,w-22f,h*.58f);round(c,r,0xffeaf0ff.toInt(),28f)
  for(i in 0..5){val x=w/2f+(i-2.5f)*28f;paint.color=wood;paint.strokeWidth=8f;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(x,r.top+40,x+if(i%2==0)10f else -10f,r.top+90,paint);paint.color=red;c.drawCircle(x,r.top+40,4f,paint)}
  center(c,"THINK. MOVE. SOLVE.",w/2f,r.top+155,23f,navy,true)
  center(c,"A new matchstick challenge every level",w/2f,r.top+184,12f,muted,false)
  play=RectF(30f,r.bottom+24f,w-30f,r.bottom+84f);btn(c,play,"PLAY",blue)
  levelSelect=RectF(30f,play.bottom+14f,w-30f,play.bottom+68f);btn(c,levelSelect,"LEVEL SELECT",white,blue)
  center(c,"16 HAND-CRAFTED PUZZLES  •  OFFLINE",w/2f,h-38f,10f,muted,true)
 }
 private fun drawGame(c:Canvas) {
  val w=width.toFloat();val h=height.toFloat();brand(c)
  home=RectF(20f,94f,72f,146f);icon(c,home,"home")
  pause=RectF(w-72f,94f,w-20f,146f);icon(c,pause,"pause")
  center(c,"LEVEL "+(level+1),w/2f,115f,15f,navy,true);center(c,levels[level].tier,w/2f,135f,9f,blue,true)
  val bar=RectF(24f,160f,w-24f,167f);round(c,bar,0xffe2e7f1.toInt(),5f);round(c,RectF(bar.left,bar.top,bar.left+bar.width()*(level+1f)/levels.size,bar.bottom),blue,5f)
  val top=h*.24f;val board=RectF(18f,top,w-18f,top+h*.35f);round(c,board,white,27f)
  center(c,levels[level].title,w/2f,top+39f,20f,navy,true)
  digitW=min(w*.19f,86f);digitH=digitW*1.52f;digitY=top+88f
  xs=floatArrayOf(w*.17f-digitW/2,w*.50f-digitW/2,w*.83f-digitW/2)
  for(i in 0..2)drawDigit(c,xs[i],digitY,digitW,digitH,current[i],i)
  center(c,if(levels[level].start[1]=='+')"+" else "−",w*.335f,digitY+digitH*.56f,32f,blue,true)
  center(c,"=",w*.665f,digitY+digitH*.56f,30f,blue,true)
  center(c,"MOVE ONE MATCH TO MAKE IT TRUE",w/2f,board.bottom-15f,10f,muted,true)
  val iy=board.bottom+16f;val info=RectF(20f,iy,w-20f,iy+80f);round(c,info,white,18f)
  txt(c,"MOVES",38f,iy+27f,10f,muted,true);txt(c,moves.toString(),38f,iy+59f,24f,navy,true)
  txt(c,"TIME",w*.38f,iy+27f,10f,muted,true);txt(c,time(elapsed),w*.38f,iy+59f,22f,navy,true)
  sound=RectF(w-80f,iy+12f,w-30f,iy+64f);icon(c,sound,if(soundOn)"sound" else "mute")
  val by=min(h-120f,info.bottom+20f)
  hintRect=RectF(22f,by,w*.48f-7f,by+52f);reset=RectF(w*.52f+7f,by,w-22f,by+52f)
  btn(c,hintRect,"HINT",pale,blue);btn(c,reset,"RESTART",white,navy)
  if(hint)center(c,levels[level].hint,w/2f,by+73f,10f,blue,false)
  if(won){next=RectF(22f,by+66f,w-22f,by+120f);btn(c,next,"NEXT LEVEL  →",green)}else next.setEmpty()
 }
 private fun drawLevels(c:Canvas) {
  val w=width.toFloat();val h=height.toFloat();brand(c)
  home=RectF(20f,94f,72f,146f);icon(c,home,"back");center(c,"CHOOSE A LEVEL",w/2f,126f,18f,navy,true)
  val gap=10f;val cell=(w-48f-gap*3)/4f
  for(i in levels.indices){val x=24f+(i%4)*(cell+gap);val y=178f+(i/4)*(cell+gap);val r=RectF(x,y,x+cell,y+cell)
   val open=i<unlocked;round(c,r,if(i==level)blue else white,17f);center(c,if(open)(i+1).toString() else "LOCK",r.centerX(),r.centerY()+4,if(open)21f else 9f,if(i==level)white else muted,true);hit["lv"+i]=r}
  center(c,"Solve a level to unlock the next",w/2f,h-38f,11f,muted,false)
 }
 private fun drawDigit(c:Canvas,x:Float,y:Float,dw:Float,dh:Float,mask:Int,d:Int) {
  for(s in 0..6){val a=seg[s];val active=mask and (1 shl s)!=0;paint.color=if(active){if(selected==d*7+s)blue else wood}else 0xffe6eaf2.toInt();paint.strokeWidth=if(active)dw*.075f else dw*.045f;paint.strokeCap=Paint.Cap.ROUND
   val x1=x+a[0]*dw;val y1=y+a[1]*dh;val x2=x+a[2]*dw;val y2=y+a[3]*dh;c.drawLine(x1,y1,x2,y2,paint)
   if(active){paint.color=red;c.drawCircle(x1,y1,dw*.034f,paint);c.drawCircle(x2,y2,dw*.034f,paint)}
  }
 }
 private fun drawModal(c:Canvas) {
  val w=width.toFloat();val h=height.toFloat();paint.color=0x990e1830.toInt();c.drawRect(0f,0f,w,h,paint)
  val r=RectF(28f,h*.31f,w-28f,h*.69f);round(c,r,white,26f)
  center(c,when(modal){1->"GAME PAUSED";2->"SETTINGS";else->"LEVEL CLEARED"},w/2,r.top+46,21f,navy,true)
  val labels=when(modal){1->listOf("RESUME","RESTART","HOME");2->listOf(if(soundOn)"SOUND  ON" else "SOUND  OFF","DONE");else->listOf("NEXT LEVEL","HOME")}
  labels.forEachIndexed{ i,s->val b=RectF(r.left+22,r.top+70+i*58,r.right-22,r.top+118+i*58);btn(c,b,s,if(i==0)blue else pale,if(i==0)white else blue);hit["m"+i]=b}
  if(modal==3)center(c,"Brilliant! Challenge completed.",w/2,r.top+65,11f,muted,false)
 }
 private fun load() {
  val q=levels[level].start;current=intArrayOf(masks[q[0].digitToInt()],masks[q[2].digitToInt()],masks[q[4].digitToInt()])
  selected=-1;moves=0;won=false;hint=false;elapsed=0;started=SystemClock.elapsedRealtime();prefs.edit().putInt("level",level+1).apply();invalidate()
 }
 private fun move(from:Int,to:Int) {
  val a=from/7;val b=from%7;val d=to/7;val s=to%7
  current[a]=current[a] and (1 shl b).inv();current[d]=current[d] or (1 shl s);selected=-1;moves++
  val q=levels[level].answer;val answer=intArrayOf(masks[q[0].digitToInt()],masks[q[2].digitToInt()],masks[q[4].digitToInt()])
  if(current.contentEquals(answer)&&moves==1){won=true;elapsed=SystemClock.elapsedRealtime()-started;unlocked=maxOf(unlocked,(level+2).coerceAtMost(levels.size));prefs.edit().putInt("unlocked",unlocked).apply();beep(true);modal=3}else beep(false)
 }
 private fun beep(ok:Boolean){if(soundOn)tone.startTone(if(ok)ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK,100)}
 private fun time(ms:Long):String {val s=(ms/1000).toInt();return "%02d:%02d".format(s/60,s%60)}
 private fun txt(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,b:Boolean){paint.color=color;paint.textSize=size;paint.typeface=if(b)android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT;paint.textAlign=Paint.Align.LEFT;c.drawText(s,x,y,paint)}
 private fun center(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,b:Boolean){paint.color=color;paint.textSize=size;paint.typeface=if(b)android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT;paint.textAlign=Paint.Align.CENTER;c.drawText(s,x,y,paint)}
 private fun round(c:Canvas,r:RectF,color:Int,rad:Float){paint.color=color;paint.style=Paint.Style.FILL;c.drawRoundRect(r,rad,rad,paint)}
 private fun btn(c:Canvas,r:RectF,s:String,color:Int,tc:Int=white){round(c,r,color,16f);center(c,s,r.centerX(),r.centerY()+5,14f,tc,true)}
 private fun pill(c:Canvas,r:RectF,s:String,color:Int,tc:Int){round(c,r,color,18f);center(c,s,r.centerX(),r.centerY()+4,12f,tc,true)}
 private fun icon(c:Canvas,r:RectF,type:String){round(c,r,white,16f);val x=r.centerX();val y=r.centerY();paint.color=navy;paint.style=Paint.Style.STROKE;paint.strokeWidth=3f;paint.strokeCap=Paint.Cap.ROUND
  when(type){
   "pause"->{c.drawLine(x-6,y-9,x-6,y+9,paint);c.drawLine(x+6,y-9,x+6,y+9,paint)}
   "home"->{val path=Path().apply{moveTo(x-13,y);lineTo(x,y-12);lineTo(x+13,y);lineTo(x+9,y);lineTo(x+9,y+12);lineTo(x+2,y+12);lineTo(x+2,y+4);lineTo(x-4,y+4);lineTo(x-4,y+12);lineTo(x-9,y+12);lineTo(x-9,y);close()};paint.style=Paint.Style.FILL;c.drawPath(path,paint)}
   "back"->{c.drawLine(x+10,y,x-9,y,paint);c.drawLine(x-9,y,x+1,y-10,paint);c.drawLine(x-9,y,x+1,y+10,paint)}
   "settings"->{c.drawCircle(x,y,9f,paint);c.drawCircle(x,y,3f,paint);for(i in 0..7){val a=i*Math.PI/4;c.drawLine(x+11*cos(a).toFloat(),y+11*sin(a).toFloat(),x+16*cos(a).toFloat(),y+16*sin(a).toFloat(),paint)}}
   "sound","mute"->{c.drawRect(x-12,y-5,x-6,y+5,paint);c.drawLine(x-6,y-5,x+2,y-12,paint);c.drawLine(x+2,y-12,x+2,y+12,paint);if(type=="sound")c.drawArc(x-5,y-12,x+16,y+12,-60f,120f,false,paint)else{c.drawLine(x+8,y-7,x+16,y+7,paint);c.drawLine(x+16,y-7,x+8,y+7,paint)}}
  };paint.style=Paint.Style.FILL
 }
 override fun onTouchEvent(e:MotionEvent):Boolean {
  if(e.action!=MotionEvent.ACTION_UP)return true
  val x=e.x;val y=e.y
  if(modal!=0){when(modal){
   1->when{hit["m0"]?.contains(x,y)==true->modal=0;hit["m1"]?.contains(x,y)==true->{modal=0;load()};hit["m2"]?.contains(x,y)==true->{modal=0;screen=0}}
   2->when{hit["m0"]?.contains(x,y)==true->{soundOn=!soundOn;prefs.edit().putBoolean("sound",soundOn).apply()};hit["m1"]?.contains(x,y)==true->modal=0}
   3->when{hit["m0"]?.contains(x,y)==true->{modal=0;level=if(level==levels.lastIndex)0 else level+1;load()};hit["m1"]?.contains(x,y)==true->{modal=0;screen=0}}
  };invalidate();return true}
  when(screen){
   0->when{play.contains(x,y)->{screen=1;load()};levelSelect.contains(x,y)->screen=2;settings.contains(x,y)->modal=2}
   1->when{home.contains(x,y)->screen=0;pause.contains(x,y)->modal=1;sound.contains(x,y)->{soundOn=!soundOn;prefs.edit().putBoolean("sound",soundOn).apply()};hintRect.contains(x,y)->hint=true;reset.contains(x,y)->load();won&&next.contains(x,y)->{level=(level+1)%levels.size;modal=0;load()};!won->boardTap(x,y)}
   2->{if(home.contains(x,y))screen=0 else hit.forEach{(k,r)->if(k.startsWith("lv")&&r.contains(x,y)){val n=k.drop(2).toInt();if(n<unlocked){level=n;screen=1;load()}}}}
  }
  invalidate();return true
 }
 private fun boardTap(x:Float,y:Float){if(y<digitY-20||y>digitY+digitH+20)return
  for(d in 0..2)for(s in 0..6){val a=seg[s];val cx=xs[d]+(a[0]+a[2])*.5f*digitW;val cy=digitY+(a[1]+a[3])*.5f*digitH
   if(abs(x-cx)<digitW*.24f&&abs(y-cy)<digitH*.08f){val id=d*7+s;val on=current[d] and (1 shl s)!=0
    if(selected<0&&on)selected=id else if(selected>=0&&!on)move(selected,id) else if(on)selected=id
    return
   }
  }
 }
 override fun onDetachedFromWindow(){tone.release();super.onDetachedFromWindow()}
}
