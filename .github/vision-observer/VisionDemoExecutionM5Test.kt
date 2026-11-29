package com.scalpatlas.app
fun main(){
  val g=VisionDemoExecutionM5()
  val side=VisionDemoExecutionM5.Side.BUY
  val sig=VisionDemoExecutionM5.Signal("CAD/CHF OTC","c1",1000,side)
  val proof=VisionDemoExecutionM5.Preflight("broker",sig.pair,1000,true,false,true,92,109,300,true,true)
  var sent=0
  val click:(VisionDemoExecutionM5.Side,String)->String={s,_->sent++;"GEST QT DEMO "+s.name+" TRANSMIS"}
  check(g.execute(sig,1000,proof,click).startsWith("BLOCAT") && sent==0)
  check(!g.arm(false,true));check(g.arm(true,true))
  check(g.execute(sig,1000,proof.copy(realVisible=true),click).startsWith("BLOCAT"))
  check(g.execute(sig,1000,proof.copy(stakeCents=228),click).startsWith("BLOCAT"))
  check(g.execute(sig,1000,proof.copy(explicitlyZeroOpen=false),click).startsWith("BLOCAT"))
  check(g.execute(sig,4000,proof.copy(at=4000),click).startsWith("BLOCAT"))
  check(sent==0)
  check(g.execute(sig,1100,proof,click).startsWith("GEST QT DEMO"))
  check(g.execute(sig.copy(candleId="c2"),1200,proof,click).startsWith("BLOCAT"))
  val receipt=VisionDemoExecutionM5.Receipt("broker",sig.pair,"order-1",side,109,1500,null,true,true)
  check(!g.open(receipt.copy(verifiedTwice=false)));check(g.open(receipt))
  check(!g.close(receipt.copy(closedAt=301500,orderId="other")))
  check(!g.close(receipt.copy(closedAt=301499)))
  check(g.close(receipt.copy(closedAt=301500)))
  check(g.execute(sig.copy(captured=302000),302000,proof.copy(at=302000),click).startsWith("BLOCAT"))
  check(sent==1)
  val sell=sig.copy(candleId="c2",captured=302000,side=VisionDemoExecutionM5.Side.SELL)
  check(g.execute(sell,302000,proof.copy(at=302000),click).startsWith("GEST QT DEMO SELL"))
  g.checkTimeout(317001)
  check(g.state==VisionDemoExecutionM5.State.UNCERTAIN)
  check(g.execute(sell.copy(candleId="c3",captured=318000),318000,proof.copy(at=318000),click).startsWith("BLOCAT"))
  check(sent==2)
  println("PASS BUY/SELL callback, demo preflight, no duplicates, verified closure, uncertain stop")
}
