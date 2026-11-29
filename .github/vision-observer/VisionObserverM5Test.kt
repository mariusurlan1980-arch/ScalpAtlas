package com.scalpatlas.app
fun main(){
  val v=VisionObserverM5
  val green=0xff20cc70.toInt();val red=0xffe64040.toInt();val bg=0xff212435.toInt()
  fun image(x:Int,y:Int):Int=when{
    x in 17..23 && y in 40..59 -> green
    x==20 && y in 35..75 -> green
    x in 37..43 && y in 30..49 -> red
    x==40 && y in 25..55 -> red
    else -> bg
  }
  val p=checkNotNull(v.read(100,120,20,3,5,110,::image))
  check(p.color==VisionObserverM5.Color.GREEN && p.body==20 && p.high==35 && p.low==75)
  val r=checkNotNull(v.read(100,120,40,3,5,110,::image))
  check(r.color==VisionObserverM5.Color.RED && r.body==20 && r.high==25 && r.low==55)
  check(v.read(100,120,60,3,5,110,::image)==null)
  check(v.read(100,120,20,3,5,110){x,y->if(x==20 && y in 25..65)green else bg}==null)
  val prev=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,40,59,35,65)
  val initial=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,55,60,52,62)
  val adverse=VisionObserverM5.Candle(VisionObserverM5.Color.RED,60,70,59,73)
  val returned=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,51,60,49,73)
  fun frame(at:Long,c:VisionObserverM5.Candle)=VisionObserverM5.Frame("CAD/CHF OTC","c1",at,true,true,92,"fixed",prev,c)
  val s=VisionObserverM5.Session()
  check(s.observe(frame(1000,initial))==null)
  check(s.observe(frame(2500,adverse))==null)
  check(s.observe(frame(4000,returned))==null)
  check(s.observe(frame(5000,returned))==null)
  check(s.observe(frame(5500,returned))?.color==VisionObserverM5.Color.GREEN)
  check(s.observe(frame(7000,returned))==null)
  s.reset()
  check(s.observe(frame(1000,returned))==null)
  check(s.observe(frame(2500,returned))==null)
  check(s.observe(frame(4000,returned))==null)
  s.reset();s.observe(frame(1000,initial));s.observe(frame(2500,adverse))
  check(s.observe(frame(4000,returned).copy(demo=false))==null)
  check(s.observe(frame(5500,returned))==null)
  check(s.observe(frame(7000,returned))==null)
  s.reset();s.observe(frame(1000,initial));s.observe(frame(2500,adverse))
  check(s.observe(frame(4000,returned).copy(scaleKey="changed"))==null)
  check(s.observe(frame(5500,returned).copy(scaleKey="changed"))==null)
  println("PASS pixel recognition, wick geometry, observed excursion, two confirmations, demo and scale guards")
}
