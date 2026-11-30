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
  // Geometry and quote transcribed from the user's AUD/CAD screenshot at 23:42.
  val aud=VisionCalibrationM5.Candidate(435,445,4,
    VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,393,407,369,415),
    VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,378,405,374,410))
  val audLines=listOf(l("AUD / CAD OTC",190,237),l("00:42:37 UTC + 3",108,304),
    l("M5 1.02400",583,373),l("02:23",527,394),
    l("1.02500",635,325),l("1.02000",635,486),l("1.01500",635,647))
  val audWords=listOf(l("AUD/CAD",155,237),l("M5",535,361),l("1.02400",636,378),
    l("02:23",527,394),l("1.02000",635,486))
  val merged=VisionChartProofM5.merge(audLines,audWords,686,1536)
  val wall=86400L-10800L+42*60L+37
  val proof=VisionChartProofM5.read(merged,686,1536,aud,0L,wall)
  check(proof?.ticks==102400L && proof.brokerSecond==wall && proof.pair=="AUD/CAD OTC")
  check(VisionChartProofM5.read(merged,686,1536,aud,0L,wall+600L)==null)
  var fail=""
  check(VisionChartProofM5.read(merged.filter{it.text!="1.02400"},686,1536,aud,0L,wall){fail=it}==null)
  check(fail=="COTAȚIE NECITITĂ")
  check(VisionChartProofM5.read(merged+l("EUR/USD OTC",190,250),686,1536,aud,0L,wall)==null)
  // EUR/RUB screenshot: a nearby price maximum can be grouped with the clock.
  val rub=VisionCalibrationM5.Candidate(435,445,4,
    VisionObserverM5.Candle(VisionObserverM5.Color.RED,909,925,899,956),
    VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,904,926,903,934))
  val rubBase=listOf(l("EUR/RUB OTC",190,237),l("M5",535,888),l("04:23",524,920),
    l("85.18110",631,904),l("85.21000",633,307),l("85.20000",632,506),l("85.19000",632,705))
  val rubWall=86400L-10800L+3600L+5*60L+37
  fun rubRead(clock:List<VisionChartProofM5.Label>)=VisionChartProofM5.read(rubBase+clock,686,1536,rub,0L,rubWall)
  check(rubRead(listOf(l("85.21021 01:05:37 UTC+3",110,296)))?.ticks==8518110L)
  check(rubRead(listOf(l("01:05:37",73,304),l("UTC+3",144,304)))?.brokerSecond==rubWall)
  check(rubRead(listOf(l("01:05:37",73,304),l("UTC",132,304),l("+3",163,304)))!=null)
  check(rubRead(listOf(l("01:05:37 UTC+3",108,304),l("01:05:38",75,304)))==null)
  check(rubRead(listOf(l("01:05:37",73,304),l("UTC+3",145,330)))==null)
  check(rubRead(listOf(l("01:05:37",73,304)))==null)
  check(rubRead(listOf(l("01:06:37 UTC+3",108,304)))==null)
  check(rubRead(listOf(l("01:05:37",73,304),l("UTC",132,304),l("+",155,304),l("3",163,304)))?.brokerSecond==rubWall)
  check(rubRead(listOf(l("01",40,304),l(":",51,304),l("05",62,304),l(":",73,304),l("37",84,304),l("UTC",132,304),l("+",155,304),l("3",163,304)))?.brokerSecond==rubWall)
  check(rubRead(listOf(l("01:05:37",73,304),l("UTC",132,304),l("+",155,304)))==null)
  check(rubRead(listOf(l("01:05:37",73,304),l("UTC",132,304),l("+",155,304),l("3",163,334)))==null)
  println("PASS mixed clock/price OCR, split timezone, conflicting digits and countdown")
  println("PASS normalized OCR, word evidence, broker local midnight, precise quote rejection")
  println("PASS transcribed broker chart geometry, active position rejection and countdown consistency")
}
