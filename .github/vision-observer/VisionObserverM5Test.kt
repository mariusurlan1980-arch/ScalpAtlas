package com.scalpatlas.app
private fun testQuoteLineGap643(){
  val red=0xffef4030.toInt();val blue=0xff50688a.toInt();val dark=0xff202030.toInt()
  fun px(x:Int,y:Int):Int=when{
    y in 50..51 && x in 60..150 -> blue
    y in 50..51 && x in 36..44 -> blue
    y in 35..68 && x in 36..44 -> red
    else -> dark
  }
  check(VisionObserverM5.read(200,120,40,4,10,110,::px)?.body==34)
  check(VisionObserverM5.read(200,120,40,4,10,110){x,y->if(x>=60 && y in 50..51)dark else px(x,y)}==null)
}
fun main(){
  testQuoteLineGap643()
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
  fun frame(at:Long,c:VisionObserverM5.Candle)=VisionObserverM5.Frame("CAD/CHF OTC","c1",at,true,true,92,"fixed",prev,c,true,true)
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
  // Explicit closed/forming flags and mirrored red direction.
  s.reset();check(s.observe(frame(1000,initial).copy(previousClosed=false))==null)
  check(s.observe(frame(2500,adverse))==null)
  check(s.observe(frame(4000,returned))==null)
  check(s.observe(frame(5500,returned))==null)
  fun mirror(c:VisionObserverM5.Candle)=VisionObserverM5.Candle(
    if(c.color==VisionObserverM5.Color.GREEN)VisionObserverM5.Color.RED else VisionObserverM5.Color.GREEN,
    100-c.bottom,100-c.top,100-c.low,100-c.high)
  fun sellFrame(at:Long,c:VisionObserverM5.Candle)=frame(at,c).copy(
    candleId="sell",previous=mirror(prev),live=mirror(c))
  s.reset();s.observe(sellFrame(1000,initial));s.observe(sellFrame(2500,adverse))
  s.observe(sellFrame(4000,returned))
  val sell=checkNotNull(s.observe(sellFrame(5500,returned)))
  check(sell.color==VisionObserverM5.Color.RED)
  s.reset();s.observe(frame(1000,initial));s.observe(frame(2500,adverse));s.observe(frame(4000,returned))
  val buy=checkNotNull(s.observe(frame(5500,returned)))
  // An old wick must never authorize an entry after rotation.
  val scan=VisionObserverM5.Session(visibleWick=true)
  check(scan.observe(frame(1000,returned))==null)
  check(scan.observe(frame(2500,returned))==null)
  check(scan.observe(frame(3900,returned))==null)
  check(scan.observe(frame(4000,returned))==null)
  scan.reset()
  val weak=returned.copy(low=65)
  check(scan.observe(frame(1000,weak))==null)
  check(scan.observe(frame(2500,weak))==null)
  check(scan.observe(frame(4000,weak))==null)
  scan.reset()
  check(scan.observe(sellFrame(1000,returned))==null)
  check(scan.observe(sellFrame(2500,returned))==null)
  check(scan.observe(sellFrame(4000,returned))==null)
  scan.reset()
  scan.observe(frame(1000,returned));scan.observe(frame(2500,returned))
  check(scan.observe(frame(4000,returned).copy(demo=false))==null)
  scan.reset()
  scan.observe(frame(1000,initial));scan.observe(frame(2500,adverse))
  scan.observe(frame(4000,returned))
  check(scan.observe(frame(5500,returned))?.color==VisionObserverM5.Color.GREEN)
  scan.reset()
  scan.observe(sellFrame(1000,initial));scan.observe(sellFrame(2500,adverse))
  scan.observe(sellFrame(4000,returned))
  check(scan.observe(sellFrame(5500,returned))?.color==VisionObserverM5.Color.RED)
  scan.reset()
  scan.observe(frame(1000,initial));scan.observe(frame(2500,adverse))
  scan.observe(frame(6500,adverse));scan.observe(frame(10500,adverse))
  check(scan.observe(frame(13000,returned))==null)
  check(scan.observe(frame(14500,returned))==null)
  scan.reset()
  scan.observe(frame(1000,adverse));scan.observe(frame(2500,returned))
  check(scan.observe(frame(4000,returned))==null)
  println("PASS old wick rejected, fresh BUY/SELL, expired shock rejected")
  val ledger=VisionEvaluationM5()
  fun quote(at:Long,ticks:Long)=VisionEvaluationM5.Quote("CAD/CHF OTC",at,ticks,5,true,true)
  check(ledger.enter(frame(5500,returned),buy,quote(5500,100000)))
  check(!ledger.enter(sellFrame(5500,returned),sell,quote(5500,100000)))
  check(ledger.settle(quote(305499,100100))==null)
  check(ledger.settle(quote(305500,100100).copy(pair="EUR/USD OTC"))==null)
  check(ledger.settle(quote(305500,100100))?.outcome==VisionEvaluationM5.Outcome.WIN)
  check(!ledger.enter(frame(5500,returned),buy,quote(5500,100000)))
  check(ledger.enter(sellFrame(310000,returned),sell,quote(310000,100000)))
  check(ledger.settle(quote(610000,100100))?.outcome==VisionEvaluationM5.Outcome.LOSS)
  check(ledger.enter(frame(620000,returned).copy(candleId="draw"),buy,quote(620000,100000)))
  check(ledger.settle(quote(920000,100000))?.outcome==VisionEvaluationM5.Outcome.DRAW)
  check(ledger.enter(frame(930000,returned).copy(candleId="unknown"),buy,quote(930000,100000)))
  check(ledger.expire(1232001)?.outcome==VisionEvaluationM5.Outcome.UNKNOWN)
  check(ledger.stats()==VisionEvaluationM5.Stats(4,1,1,1,1,0))
  val diag=EntryDiagnostics661()
  repeat(10){diag.frame();diag.eligible();diag.candles();diag.proof()}
  diag.pending();diag.stale();diag.stage("ȘOC TEST")
  diag.signal("ȘOC • BUTON NATIV NECONFIRMAT")
  diag.signal("GEST QT DEMO BUY TRANSMIS")
  diag.signal(null)
  check(diag.frames==10L && diag.signals==3L && diag.submitted==1L && diag.blocked==2L)
  check(diag.pending==1L && diag.stale==1L && diag.lastBlock=="FĂRĂ AUTORIZARE")
  println("PASS diagnostics counters and blocked/submitted distinction")
  val freshWick662=VisionObserverM5.Session(visibleWick=true)
  val wp=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,40,59,35,65)
  val wa=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,55,60,52,62)
  val wb=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,51,60,49,73)
  fun wf662(at:Long,c:VisionObserverM5.Candle)=VisionObserverM5.Frame("PAIR-1","W",at,true,true,92,"fixed",wp,c,true,true)
  check(freshWick662.observe(wf662(1000,wa))==null)
  check(freshWick662.observe(wf662(2500,wb))==null)
  check(freshWick662.observe(wf662(4000,wb))!=null)
  freshWick662.reset()
  check(freshWick662.observe(wf662(1000,wb))==null)
  check(freshWick662.observe(wf662(2500,wb))==null)
  check(freshWick662.observe(wf662(4000,wb))==null)
  testRepeatedRegression659()
  testVisionBridge()
  testChartProof()
  testRotation639()
  testCycle640()
  check(VisionHeader644.account(false,false,true))
  check(!VisionHeader644.account(true,true,true))
  check(!VisionHeader644.account(false,false,false))
  check(VisionHeader644.payout(null,92)==92)
  check(VisionHeader644.payout(79,92)==null)
  check(VisionHeader644.pair("A", "B")==null)
  check(VisionHeader644.pair(null,"AUD/CAD OTC")=="AUD/CAD OTC")
  println("PASS native header fallback and conflict guards")
  println("PASS pixel recognition, wick geometry, observed excursion, two confirmations, demo and scale guards")
}

/** Repeated offline replay; not a live Android/broker integration test. */
private fun testRepeatedRegression659(){
  val rotation=VisionRotation639()
  val rows=(1..10).map{"PAIR-$it"}
  var pair=rows.first()
  var t=1000L
  repeat(50){i->
    check(rotation.confirmed(pair,t)==null)
    check(rotation.confirmed(pair,t+1500)==30000L)
    for(dt in 6500L..31500L step 5000L)
      check(rotation.confirmed(pair,t+dt)==31500L-dt)
    check(rotation.count()==i%9+1 || rotation.count() in 1..10)
    val next=checkNotNull(rotation.choose(rows))
    check(next!=pair)
    rotation.selected(next,t+32000)
    check(rotation.confirmed(pair,t+32500)==null)
    pair=next;t+=34000
  }
  val engine=VisionObserverM5.Session(visibleWick=true)
  val exec=VisionDemoExecutionM5()
  check(exec.arm(true,true))
  var sent=0
  val prev=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,40,59,35,65)
  val first=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,55,60,52,62)
  val adverse=VisionObserverM5.Candle(VisionObserverM5.Color.RED,60,70,59,73)
  val returned=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,51,60,49,73)
  fun mirror(c:VisionObserverM5.Candle)=VisionObserverM5.Candle(
    if(c.color==VisionObserverM5.Color.GREEN)VisionObserverM5.Color.RED else VisionObserverM5.Color.GREEN,
    100-c.bottom,100-c.top,100-c.low,100-c.high)
  var balance=157244L
  repeat(50){i->
    val start=10_000L+i*330_000L
    val p=rows[i%10];val id="c$i";val sell=i%2==1
    fun frame(at:Long,c:VisionObserverM5.Candle)=VisionObserverM5.Frame(p,id,at,true,true,92,"fixed",
      if(sell)mirror(prev) else prev,if(sell)mirror(c) else c,true,true)
    check(engine.observe(frame(start,first))==null)
    check(engine.observe(frame(start+1500,adverse))==null)
    check(engine.observe(frame(start+3000,returned))==null)
    val obs=checkNotNull(engine.observe(frame(start+4500,returned)))
    check(obs.color==if(sell)VisionObserverM5.Color.RED else VisionObserverM5.Color.GREEN)
    val now=start+4500
    val side=if(sell)VisionDemoExecutionM5.Side.SELL else VisionDemoExecutionM5.Side.BUY
    val sig=VisionDemoExecutionM5.Signal(p,id,now,side)
    val proof=VisionDemoExecutionM5.Preflight("broker",p,now,true,false,true,92,109,300,true,true)
    val send:(VisionDemoExecutionM5.Side,String)->String={s,_->sent++;"GEST QT DEMO "+s.name+" TRANSMIS"}
    check(exec.execute(sig,now,proof.copy(realVisible=true),send).startsWith("BLOCAT"))
    check(exec.execute(sig,now,proof.copy(explicitlyZeroOpen=false),send).startsWith("BLOCAT"))
    check(exec.execute(sig,now,proof,send).startsWith("GEST QT DEMO"))
    check(exec.execute(sig,now+1,proof,send).startsWith("BLOCAT"))
    val receipt=VisionDemoExecutionM5.Receipt("broker",p,"order$i",side,109L,now+1000,null,true,true)
    check(exec.open(receipt))
    check(!exec.close(receipt.copy(closedAt=now+299000)))
    val c=VisionCycle640(p,balance,now)
    check(c.sample(VisionCycle640.Sample(p,now+1000,1,balance-109L))==VisionCycle640.State.WAIT_OPEN)
    check(c.sample(VisionCycle640.Sample(p,now+2500,1,balance-109L))==VisionCycle640.State.ACTIVE)
    check(c.sample(VisionCycle640.Sample(p,now+100000,0,balance-109L))==VisionCycle640.State.ACTIVE)
    check(!RotationEvidence645.canNavigate(true,0,false,now+100000,now+100000,false))
    val after=when(i%3){0->balance+100L;1->balance-109L;else->balance}
    check(c.sample(VisionCycle640.Sample(p,now+301000,0,after))==VisionCycle640.State.WAIT_CLOSE)
    check(c.sample(VisionCycle640.Sample(p,now+303000,0,after))==VisionCycle640.State.CLOSED)
    check(exec.close(receipt.copy(closedAt=now+303000)))
    check(exec.state==VisionDemoExecutionM5.State.READY)
    check(exec.execute(sig,now+303000,proof,send).startsWith("BLOCAT"))
    balance=after
  }
  check(sent==50)
  println("PASS repeated regression: 50 rotations and 50 simulated cycles, alternating BUY/SELL, WIN/LOSS/DRAW, no early close or Real")
}
