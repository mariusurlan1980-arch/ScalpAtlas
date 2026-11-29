package com.scalpatlas.app
internal fun testRotation639(){
  val r=VisionRotation639()
  check(r.confirmed("A",1000)==null)
  check(r.confirmed("A",2500)==30000L)
  check(r.confirmed("A",32499)==1L)
  check(r.confirmed("A",32500)==0L)
  check(r.choose(listOf("A","B"))=="B")
  r.selected("B",33000)
  check(r.confirmed("A",34000)==null)
  check(r.confirmed("B",35000)==null)
  check(r.confirmed("B",36500)==30000L)
  check(r.count()==2)
  r.invalidate()
  check(r.confirmed("B",50000)==null)
  check(r.confirmed("B",51500)==30000L)
  check(r.choose(listOf("A","B"))==null)
  println("PASS rotation: two chart reads, full 30 seconds, verified selection and no premature recycling")
}
