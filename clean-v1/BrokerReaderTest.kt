package scalpatlas.clean
fun testBrokerReader(){
    fun l(id:Int,s:String,x:Float,y:Float)=Label(id,s,x,y,x+.08f,y+.018f)
    val pkg="com.pocketoption.broker"
    val header=l(1,"QT Demo",.65f,.07f)
    val zero=l(2,"Tranzacții deschise: 0",.04f,.90f)
    val chart=listOf(header,zero,l(3,"EUR/CHF OTC",.12f,.16f),
        l(4,"CUMPĂRAȚI",.15f,.80f),l(5,"92%",.15f,.84f),
        l(6,"VINDEȚI",.68f,.80f),l(7,"92%",.68f,.84f))
    val a=BrokerReader.read(pkg,1000,chart)
    check(a.frame.account==Account.DEMO && a.frame.position==Position.FREE && a.frame.payout==92)
    check(a.frame.pair=="EUR/CHF OTC" && a.selectorIds==setOf(3))
    check(BrokerReader.read(pkg,1000,chart.filter{it.id!=2}).frame.position==Position.UNKNOWN)
    check(BrokerReader.read(pkg,1000,chart+ l(8,"QT Real",.65f,.11f)).frame.account==Account.UNKNOWN)
    check(BrokerReader.read(pkg,1000,chart.map{if(it.id==1)it.copy(text="QT Real")else it}).frame.account==Account.REAL)
    val option=chart+l(8,"QT Real",.65f,.30f)
    check(BrokerReader.read(pkg,1000,option).frame.account==Account.UNKNOWN)
    val conflict=BrokerReader.read(pkg,1000,option).frame
    check(Engine().observe(conflict,1000,true).action==null)
    check(BrokerReader.read(pkg,1000,chart).frame.account==Account.DEMO)
    val withoutCount=chart.filter{it.id!=2}
    check(BrokerReader.read(pkg,1000,withoutCount+l(40,"Tranzacții",.05f,.90f)+l(41,"0",.20f,.90f)).frame.position==Position.UNKNOWN)
    check(BrokerReader.explicitPositionState("Poziții deschise","0")=="pozitii deschise 0")
    check(BrokerReader.explicitPositionState("Open positions:","2")=="open positions 2")
    check(BrokerReader.explicitPositionState("Tranzacții","0")==null)
    check(BrokerReader.explicitPositionState("Open positions","unknown")==null)
    check(BrokerReader.openCount("0 tranzacții deschise")==0)
    check(BrokerReader.openCount("2 open positions")==2)
    val splitHeading=Label(50,"Poziții deschise",.05f,.90f,.25f,.925f)
    val splitZero=Label(51,"0",.26f,.90f,.28f,.925f)
    check(BrokerReader.read(pkg,1000,withoutCount+splitHeading+splitZero).frame.position==Position.FREE)
    check(BrokerReader.read(pkg,1000,withoutCount+splitHeading+splitZero.copy(text="2")).frame.position==Position.ACTIVE)
    check(BrokerReader.read(pkg,1000,withoutCount+splitHeading+splitZero.copy(top=.82f,bottom=.845f)).frame.position==Position.UNKNOWN)
    val footer=Label(52,"Tranzacții",.05f,.90f,.20f,.925f)
    val badge=Label(53,"1",.18f,.86f,.20f,.88f)
    check(BrokerReader.read(pkg,1000,withoutCount+footer+badge).frame.position==Position.ACTIVE)
    check(BrokerReader.read(pkg,1000,withoutCount+footer+badge.copy(text="0")).frame.position==Position.UNKNOWN)
    check(BrokerReader.read(pkg,1000,withoutCount+footer.copy(text="Tranzacții (2)")).frame.position==Position.ACTIVE)
    check(BrokerReader.read(pkg,1000,withoutCount+footer.copy(text="Tranzacții (0)")).frame.position==Position.UNKNOWN)
    check(BrokerReader.read(pkg,1000,chart+footer+badge).frame.position==Position.ACTIVE)
    for(label in listOf("Open positions (0)","Tranzactii deschise 0","Nicio tranzacție deschisă","No open trades")){
        check(BrokerReader.read(pkg,1000,withoutCount+l(40,label,.05f,.90f)).frame.position==Position.FREE)
    }
    check(BrokerReader.read(pkg,1000,chart+l(40,"Poziții active: 2",.05f,.88f)).frame.position==Position.ACTIVE)
    check(BrokerReader.positionEvidence("1,421.40 USD")==null)
    check(BrokerReader.positionEvidence("Tranzacții")=="tranzactii")
    println("PASS selected account, conflicting option veto, real header latch, explicit position count and diagnostic privacy")
    check(BrokerReader.read("other",1000,chart).frame.account==Account.UNKNOWN)
    val list=BrokerReader.read(pkg,2000,listOf(header,zero,l(9,"Valute",.1f,.26f),
        l(10,"AUD/CAD OTC",.15f,.34f),l(11,"92%",.78f,.34f),
        l(12,"EUR/GBP OTC",.15f,.41f),l(13,"91%",.78f,.41f)))
    check(list.frame.screen==Screen.CURRENCIES)
    check(list.frame.quotes.toSet()==setOf(Quote("AUD/CAD OTC",92),Quote("EUR/GBP OTC",91)))
    val motor=Engine()
    check(motor.observe(a.frame,1000,false).seconds==60)
    check(motor.observe(a.frame.copy(at=61000),61000,false).action==Action.OpenCurrencies)
    check(motor.observe(list.frame.copy(at=62000),62000,false).action==Action.Select("AUD/CAD OTC"))
    val confirmed=BrokerReader.read(pkg,63000,chart.map{if(it.id==3)it.copy(text="AUD/CAD OTC")else it})
    check(motor.observe(confirmed.frame,63000,false).seconds==60)
    val orderChart=chart+listOf(l(20,"00:05:00",.13f,.74f),l(21,"1",.67f,.74f),
        l(22,"M5",.75f,.43f),l(23,"08:09:23 UTC+3",.12f,.19f))
    val order=BrokerReader.read(pkg,64000,orderChart)
    check(order.frame.fiveMinute && order.frame.stakeCents==100L && order.frame.candleId=="+3:97")
    check(order.buyIds==setOf(4)&&order.sellIds==setOf(6))
    check(!BrokerReader.read(pkg,65000,orderChart.filter{it.id!=20}).frame.fiveMinute)
    check(BrokerReader.stakeCents("1,09")==109L && BrokerReader.stakeCents("0")==null)
    println("PASS synthetic accessibility chart/list/92% and controller integration")
}
