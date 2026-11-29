package com.scalpatlas.app
internal fun testCycle640(){
  val c=VisionCycle640("A",100000,1000)
  fun s(at:Long,count:Int,balance:Long,pair:String="A")=VisionCycle640.Sample(pair,at,count,balance)
  check(c.sample(s(2000,1,99891))==VisionCycle640.State.WAIT_OPEN)
  check(c.sample(s(3500,1,99891))==VisionCycle640.State.ACTIVE)
  check(c.sample(s(301000,0,100100))==VisionCycle640.State.WAIT_CLOSE)
  check(c.sample(s(303000,0,100100))==VisionCycle640.State.CLOSED)
  val d=VisionCycle640("A",100000,1000)
  check(d.sample(s(17000,0,100000))==VisionCycle640.State.UNKNOWN)
  val e=VisionCycle640("A",100000,1000)
  e.sample(s(2000,1,99891));e.sample(s(3500,1,99891))
  check(e.sample(s(5000,0,100000))==VisionCycle640.State.UNKNOWN)
  val f=VisionCycle640("A",100000,1000)
  check(f.sample(s(2000,1,99891,"B"))==VisionCycle640.State.UNKNOWN)
  println("PASS continuous demo cycle: debit, open, five-minute lock, double settlement, unknown stop")
}
