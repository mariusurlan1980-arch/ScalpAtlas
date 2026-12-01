package scalpatlas.clean

/** Read-only normalized accessibility labels. No guesses from coordinates alone. */
data class Label(val id:Int,val text:String,val left:Float,val top:Float,val right:Float,val bottom:Float){
    val x get()=(left+right)/2
    val y get()=(top+bottom)/2
    val height get()=bottom-top
}
data class BrokerView(val frame:Frame,val selectorIds:Set<Int>,val rowIds:Map<String,Set<Int>>,val detail:String)
object BrokerReader {
    private val pairPattern=Regex("""(?i)\b([A-Z]{3})\s*/\s*([A-Z]{3})(?:\s*\(?\s*(OTC)\s*\)?)?""")
    private val pct=Regex("""(?<!\d)(\d{1,3})\s*%(?!\d)""")
    private val real=Regex("""(?i)\bQT\s*Real\b""")
    private val demo=Regex("""(?i)\bQT\s*Demo\b""")
    private val count=Regex("""(?i)^(?:tranzac[țţt]ii deschise|pozi[țţt]ii deschise|open trades|open positions)\s*:\s*(\d+)$""")
    fun pairNames(s:String):Set<String> = pairPattern.findAll(s).map(::normalizePair).toSet()
    private fun pair(s:String):String?=pairNames(s).singleOrNull()
    private fun normalizePair(it:MatchResult):String=run{
        it.groupValues[1].uppercase(java.util.Locale.ROOT)+"/"+it.groupValues[2].uppercase(java.util.Locale.ROOT)+
            if(it.groupValues[3].isNotEmpty())" OTC" else ""
    }
    private fun valid(l:Label)=l.left>=0 && l.right<=1 && l.top>=0 && l.bottom<=1 &&
        l.right>l.left && l.bottom>l.top
    fun read(pkg:String,at:Long,raw:List<Label>):BrokerView{
        val labels=raw.filter(::valid)
        val account=when{
            pkg !in setOf("com.pocketoption.broker","com.potradeweb")->Account.UNKNOWN
            labels.any{real.containsMatchIn(it.text)}->Account.REAL
            labels.any{it.x in .42f.. .90f && it.y<.19f && demo.containsMatchIn(it.text)}->Account.DEMO
            else->Account.UNKNOWN
        }
        val counts=labels.mapNotNull{count.matchEntire(it.text.trim())?.groupValues?.get(1)?.toIntOrNull()}.distinct()
        // A missing badge is not proof of zero. Optical confirmation is a separate adapter.
        val position=when{
            counts.any{it>0}->Position.ACTIVE
            counts==listOf(0)->Position.FREE
            else->Position.UNKNOWN
        }
        val header=labels.filter{it.text.trim().equals("Valute",true)||it.text.trim().equals("Currencies",true)}
            .minByOrNull{it.height}
        if(header!=null){
            val rows=labels.filter{it.y>header.bottom && it.y<.75f && it.x<.65f && it.height<.085f}
                .mapNotNull{l->pair(l.text)?.let{it to l}}
            val quotes=mutableListOf<Quote>()
            val ids=mutableMapOf<String,MutableSet<Int>>()
            for((name,l) in rows){
                val values=(listOf(l)+labels.filter{it.x>l.x && it.x>.55f && kotlin.math.abs(it.y-l.y)<.015f && it.height<.085f})
                    .flatMap{pct.findAll(it.text).map{m->m.groupValues[1].toInt()}.toList()}.distinct()
                if(values.size!=1)continue
                quotes.add(Quote(name,values.single()))
                ids.getOrPut(name){mutableSetOf()}.add(l.id)
            }
            return BrokerView(Frame(at,account,Screen.CURRENCIES,position,quotes=quotes),emptySet(),ids,
                "LISTĂ: "+quotes.count{it.payout==92}+" rânduri 92%")
        }
        val selectors=labels.filter{it.x<.52f && it.y in .12f.. .24f && it.height<.075f && pair(it.text)!=null}
        val names=selectors.mapNotNull{pair(it.text)}.distinct()
        val selected=names.singleOrNull()
        val buy=labels.filter{it.x<.49f && it.y in .74f.. .97f}
            .flatMap{pct.findAll(it.text).map{m->m.groupValues[1].toInt()}.toList()}.distinct().singleOrNull()
        val sell=labels.filter{it.x>.51f && it.y in .74f.. .97f}
            .flatMap{pct.findAll(it.text).map{m->m.groupValues[1].toInt()}.toList()}.distinct().singleOrNull()
        val hasBuy=labels.any{it.x<.49f && it.y>.74f && Regex("""(?i)^(?:BUY|CUMPĂRAȚI|CUMPARATI)(?:\s+\d+%)?$""").matches(it.text.trim())}
        val hasSell=labels.any{it.x>.51f && it.y>.74f && Regex("""(?i)^(?:SELL|VINDEȚI|VINDETI)(?:\s+\d+%)?$""").matches(it.text.trim())}
        val payout=buy?.takeIf{it==sell && hasBuy && hasSell}
        val screen=if(selected!=null && payout!=null)Screen.CHART else Screen.UNKNOWN
        return BrokerView(Frame(at,account,screen,position,selected,payout),selectors.map{it.id}.toSet(),emptyMap(),
            "CONT: "+account+" · POZIȚII: "+position+" · GRAFIC: "+(selected?:"?")+" · PAYOUT: "+(payout?.toString()?:"?"))
    }
}
