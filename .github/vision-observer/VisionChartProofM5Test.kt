package com.scalpatlas.app
internal fun testChartProof(){
  // Coordinates transcribed from a 686 x 1536 QT Demo chart screenshot.
  val p=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,348,404,323,437)
  val q=VisionObserverM5.Candle(VisionObserverM5.Color.RED,352,385,348,396)
  val c=VisionCalibrationM5.Candidate(435,445,4,p,q)
  fun l(t:String,x:Int,y:Int)=VisionChartProofM5.Label(t,x,y)
  val labels=listOf(l("CAD/CHF OTC",198,237),l("10:22:18 UTC+3",108,304),
    l("M5",535,369),l("02:42",527,402),l("0.57626",635,385),
    l("0.57500",636,415),l("0.57000",635,614),l("0.56500",635,811))
  check(VisionChartProofM5.read(labels,686,1536,c,0L)?.ticks==57626L)
  check(VisionChartProofM5.read(labels+l("▲$43.20",389,338),686,1536,c,0L)==null)
  check(VisionChartProofM5.read(labels.filter{it.text!="02:42"},686,1536,c,0L)==null)
  check(VisionChartProofM5.read(labels.map{if(it.text=="02:42")it.copy(text="04:42")else it},686,1536,c,0L)==null)
  println("PASS transcribed broker chart geometry, active position rejection and countdown consistency")
}
