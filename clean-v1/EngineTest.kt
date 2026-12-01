package scalpatlas.clean
fun main(){
    testBrokerReader()
    testCandleReader()
    fun chart(t:Long,pair:String="A",payout:Int=92,position:Position=Position.FREE,
        account:Account=Account.DEMO,colour:Colour=Colour.UNKNOWN,id:String?=null)=
        Frame(t,account,Screen.CHART,position,pair,payout,previous=colour,current=colour,candleId=id,fiveMinute=true,stakeCents=100L,opticalAt=t)
    fun list(t:Long,vararg q:Quote)=Frame(t,Account.DEMO,Screen.CURRENCIES,Position.FREE,quotes=q.toList())
    val e=Engine()
    check(e.observe(chart(1000),1000,false).seconds==60)
    check(e.tick(31000).seconds==30)
    check(e.tick(61000).seconds==0 && e.tick(61000).action==null)
    check(e.observe(chart(61000),61000,false).action==Action.OpenCurrencies)
    check(e.observe(chart(62000),62000,false).action==null)
    check(e.observe(list(62500,Quote("A",92),Quote("B",91),Quote("C",92)),62500,false).action==Action.Select("C"))
    check(e.observe(chart(63000,"C"),63000,false).seconds==60)
    check(e.tick(64000).seconds==59)
    val noAck=Engine()
    check(noAck.observe(chart(1000,payout=36),1000,true).action==Action.OpenCurrencies)
    check(noAck.observe(chart(3000,payout=36),3000,true).status=="LISTA NU S-A DESCHIS")
    check(noAck.observe(chart(5000,payout=36),5000,true).action==null)
    val contradictory=Engine()
    check(contradictory.observe(list(1000,Quote("B",92),Quote("B",90)),1000,true).action==null)
    val stale=Engine()
    check(stale.observe(chart(1000),4000,true).action==null)
    check(stale.observe(chart(5000,position=Position.UNKNOWN),5000,true).action==null)
    val buy=Engine()
    check(buy.observe(chart(1000,colour=Colour.GREEN,id="1"),1000,true).action==null)
    check(buy.observe(chart(2499,colour=Colour.GREEN,id="1"),2499,true).action==null)
    check(buy.observe(chart(2500,colour=Colour.GREEN,id="1"),2500,true).action==Action.Order("A",Side.BUY,"1"))
    check(buy.observe(chart(3000,position=Position.ACTIVE),3000,true).action==null)
    check(buy.observe(chart(61000,position=Position.ACTIVE),61000,true).action==null)
    check(buy.observe(chart(302000),302000,true).action==null)
    check(buy.observe(chart(303500),303500,true).seconds==60)
    val sell=Engine()
    sell.observe(chart(1000,colour=Colour.RED,id="2"),1000,true)
    check(sell.observe(chart(2500,colour=Colour.RED,id="2"),2500,true).action==Action.Order("A",Side.SELL,"2"))
    check(sell.observe(chart(10000),10000,true).status=="OPRIT · ORDIN NECONFIRMAT")
    val reused=Engine()
    reused.observe(chart(1000,colour=Colour.GREEN,id="3"),1000,true)
    check(reused.observe(chart(2500,colour=Colour.GREEN,id="3").copy(opticalAt=1000),2500,true).action==null)
    check(reused.observe(chart(2600,colour=Colour.GREEN,id="3").copy(stakeCents=200L),2600,true).action==null)
    check(reused.observe(chart(4200,colour=Colour.GREEN,id="3").copy(stakeCents=200L),4200,true).action==Action.Order("A",Side.BUY,"3"))
    check(reused.orderLocked())
    reused.rejectedBeforeOrderDispatch(Action.Order("A",Side.BUY,"3"))
    check(!reused.orderLocked())
    check(reused.observe(chart(6000),6000,true).action==null)
    val restored=Engine()
    restored.restoreOrderLock(1000,true)
    check(restored.observe(chart(2000),2000,true).action==null)
    check(restored.observe(chart(300999),300999,true).action==null)
    check(restored.observe(chart(301000),301000,true).seconds==60)
    val uncertain=Engine()
    uncertain.restoreOrderLock(1000,false)
    check(uncertain.observe(chart(400000),400000,true).status=="OPRIT · ORDIN NECONFIRMAT")
    check(uncertain.orderLocked())
    val real=Engine()
    check(real.observe(chart(1000,account=Account.REAL),1000,true).action==null)
    check(real.observe(chart(2000),2000,true).status=="OPRIT · REAL")
    val unknown=Engine()
    check(unknown.observe(chart(1000,account=Account.UNKNOWN),1000,true).action==null)
    // Verify ten genuinely distinct chart confirmations across two list viewports.
    val rotation=Engine()
    val names=listOf("A","B","C","D","E","F","G","H","I","J")
    var t=1000L
    check(rotation.observe(chart(t,names.first()),t,false).seconds==60)
    for(index in 1 until names.size){
        t+=60000L
        check(rotation.observe(chart(t,names[index-1]),t,false).action==Action.OpenCurrencies)
        t+=200L
        val already=names.take(index).map{Quote(it,92)}
        val view=list(t,*already.toTypedArray()).copy(listCanScrollForward=true)
        check(rotation.observe(view,t,false).action==Action.ScrollCurrencies(true))
        t+=200L
        check(rotation.observe(view.copy(at=t),t,false).action==null)
        t+=200L
        check(rotation.observe(list(t,Quote("LOW",91),Quote(names[index],92)),t,false).action==Action.Select(names[index]))
        t+=200L
        check(rotation.observe(chart(t,names[index-1]),t,false).action==null)
        t+=200L
        check(rotation.observe(chart(t,names[index]),t,false).seconds==60)
    }
    t+=60000L
    check(rotation.observe(chart(t,"J"),t,false).action==Action.OpenCurrencies)
    t+=200L
    check(rotation.observe(list(t,Quote("J",92),Quote("A",92)),t,false).action==Action.Select("A"))
    val stuck=Engine()
    check(stuck.observe(list(1000,Quote("X",36)).copy(listCanScrollForward=true),1000,false).action==Action.ScrollCurrencies(true))
    check(stuck.observe(list(3000,Quote("X",36)).copy(listCanScrollForward=true),3000,false).status=="DERULARE NECONFIRMATĂ")
    check(stuck.observe(list(4000,Quote("X",36)).copy(listCanScrollForward=true),4000,false).action==null)
    check(BrokerReader.pairNames("🇪🇺 EUR / CHF (OTC)")==setOf("EUR/CHF OTC"))
    println("PASS: ten distinct confirmed charts, list scrolling, no false acknowledgement, canonical labels")
    println("PASS: countdown, rotation, 92% filter, acknowledgments, BUY/SELL, one trade, five minutes, stale/unknown/Real safety")
}
