package scalpatlas.clean

/** Read-only normalized accessibility labels. No guesses from coordinates alone. */
data class Label(val id:Int,val text:String,val left:Float,val top:Float,val right:Float,val bottom:Float){
    val x get()=(left+right)/2
    val y get()=(top+bottom)/2
    val height get()=bottom-top
}
data class BrokerView(val frame:Frame,val selectorIds:Set<Int>,val rowIds:Map<String,Set<Int>>,val detail:String,val buyIds:Set<Int> = emptySet(),val sellIds:Set<Int> = emptySet())
object BrokerReader {
    private val pairPattern=Regex("""(?i)\b([A-Z]{3})\s*/\s*([A-Z]{3})(?:\s*\(?\s*(OTC)\s*\)?)?""")
    private val pct=Regex("""(?<!\d)(\d{1,3})\s*%(?!\d)""")
    private val real=Regex("""(?i)\bQT\s*Real\b""")
    private val demo=Regex("""(?i)\bQT\s*Demo\b""")
    private fun fold(s:String)=java.text.Normalizer.normalize(s.trim().lowercase(java.util.Locale.ROOT),java.text.Normalizer.Form.NFD).replace(Regex("""\p{M}"""),"").replace(Regex("""\s+""")," ")
    // Explicit open-position count only, never a generic Transactions count or an isolated 0.
    private val count=Regex("""^(?:tranzactii deschise|pozitii deschise|open trades|open positions|active trades|active positions|tranzactii active|pozitii active)\s*(?:[:·]\s*)?(?:\((\d{1,3})\)|(\d{1,3}))$""")
    private val noOpen=Regex("""^(?:nu exista (?:tranzactii|pozitii) (?:deschise|active)|nicio (?:tranzactie|pozitie) (?:deschisa|activa)|no open (?:trades|positions)|no active (?:trades|positions))$""")
    fun openCount(s:String):Int? {
        val text=fold(s)
        if(noOpen.matches(text))return 0
        val reversed=Regex("""^(\d{1,3})\s+(?:tranzactii deschise|pozitii deschise|open trades|open positions|active trades|active positions|tranzactii active|pozitii active)$""").matchEntire(text)
        if(reversed!=null)return reversed.groupValues[1].toIntOrNull()
        val m=count.matchEntire(text)?:return null
        return m.groupValues.drop(1).firstOrNull{it.isNotEmpty()}?.toIntOrNull()
    }
    // Android may expose the count in stateDescription instead of text.
    // Only combine a semantic open-position heading with a numeric state from
    // the same accessibility node. Generic Transactions is not sufficient.
    fun explicitPositionState(label:String,state:String):String?{
        val value=fold(state)
        if(!openHeading.matches(fold(label)) || !value.matches(Regex("""\d{1,3}""")))return null
        return fold(label).trimEnd(':').trim()+" "+value
    }
    // Restore the original 646 footer badge recognition, positive evidence only.
    private val openHeading=Regex("""^(?:tranzactii deschise|pozitii deschise|open trades|open positions|active trades|active positions|tranzactii active|pozitii active)\s*:?$""")
    private val footerHeading=Regex("""^(?:tranzactii|transactions|trades)$""")
    private val footerPositive=Regex("""^(?:tranzactii|transactions|trades)\s*(?:[:·]\s*)?(?:\(([1-9]\d{0,2})\)|([1-9]\d{0,2}))$""")
    private fun splitOpenCounts(labels:List<Label>):List<Int>{
        val headings=labels.filter{openHeading.matches(fold(it.text)) && it.height<=.07f && it.right-it.left<=.65f}
        return headings.mapNotNull{heading->
            labels.filter{n->n.id!=heading.id && n.left>=heading.right-.003f &&
                n.left-heading.right<=.045f && kotlin.math.abs(n.y-heading.y)<=.012f &&
                n.right-n.left<=.07f && n.height<=.045f &&
                n.text.trim().matches(Regex("""\d{1,3}"""))}
                .mapNotNull{it.text.trim().toIntOrNull()}.distinct().singleOrNull()
        }
    }
    private fun positiveFooterCounts(labels:List<Label>):List<Int>{
        val footer=labels.filter{it.x<.36f && it.y>.83f && it.height<=.07f}
        val combined=footer.mapNotNull{l->footerPositive.matchEntire(fold(l.text))?.groupValues
            ?.drop(1)?.firstOrNull{it.isNotEmpty()}?.toIntOrNull()}
        val tabs=footer.filter{footerHeading.matches(fold(it.text))}
        val badges=labels.filter{n->n.text.trim().matches(Regex("""[1-9]""")) &&
            n.right-n.left<=.08f && n.height<=.045f &&
            tabs.any{tab->kotlin.math.abs(n.x-tab.x)<.15f && n.y>=tab.y-.065f && n.y<=tab.y+.015f}}
            .mapNotNull{it.text.trim().toIntOrNull()}
        return combined+badges
    }
    fun positionEvidence(s:String):String?{
        val text=fold(s)
        openCount(s)?.let{return "OPEN_COUNT=$it"}
        // Diagnostics show only approved generic labels, never arbitrary broker text.
        return text.takeIf{it in setOf("tranzactii","transactions","trades","pozitii","positions","deschis","deschise","open","active","tranzactii deschise","open trades","open positions")}
    }
    fun pairNames(s:String):Set<String> = pairPattern.findAll(s).map(::normalizePair).toSet()
    private fun pair(s:String):String?=pairNames(s).singleOrNull()
    private fun normalizePair(it:MatchResult):String=run{
        it.groupValues[1].uppercase(java.util.Locale.ROOT)+"/"+it.groupValues[2].uppercase(java.util.Locale.ROOT)+
            if(it.groupValues[3].isNotEmpty())" OTC" else ""
    }
    fun side(s:String):Side?=when{
        Regex("""(?i)^(?:BUY|CUMPĂRAȚI|CUMPARATI)(?:\s+92\s*%)?$""").matches(s.trim())->Side.BUY
        Regex("""(?i)^(?:SELL|VINDEȚI|VINDETI)(?:\s+92\s*%)?$""").matches(s.trim())->Side.SELL
        else->null
    }
    fun stakeCents(s:String):Long?{
        val m=Regex("""^(\d{1,7})(?:[.,](\d{1,2}))?$""").matchEntire(s.trim())?:return null
        return (m.groupValues[1].toLong()*100L+m.groupValues[2].padEnd(2,'0').toLong()).takeIf{it>0}
    }
    private fun valid(l:Label)=l.left>=0 && l.right<=1 && l.top>=0 && l.bottom<=1 &&
        l.right>l.left && l.bottom>l.top
    fun read(pkg:String,at:Long,raw:List<Label>):BrokerView{
        val labels=raw.filter(::valid)
        // A menu option or a broad WebView description does not establish
        // which account is selected. Any conflicting visible Real text still
        // vetoes all actions, but only a verified active header latches Real.
        val headerLabels=labels.filter{it.x in .42f.. .90f && it.y<.19f && it.height<=.08f && it.right-it.left<=.60f}
        val headerDemo=headerLabels.any{demo.containsMatchIn(it.text)}
        val headerReal=headerLabels.any{real.containsMatchIn(it.text)}
        val anyReal=labels.any{real.containsMatchIn(it.text)}
        val account=when{
            pkg !in setOf("com.pocketoption.broker","com.potradeweb")->Account.UNKNOWN
            headerReal&&!headerDemo->Account.REAL
            anyReal||headerReal->Account.UNKNOWN
            headerDemo->Account.DEMO
            else->Account.UNKNOWN
        }
        val counts=(labels.mapNotNull{openCount(it.text)}+splitOpenCounts(labels)+positiveFooterCounts(labels)).distinct()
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
        val buyIds=labels.filter{it.x<.49f&&it.y in .76f.. .85f&&side(it.text)==Side.BUY}.map{it.id}.toSet()
        val sellIds=labels.filter{it.x>.51f&&it.y in .76f.. .85f&&side(it.text)==Side.SELL}.map{it.id}.toSet()
        val duration=labels.any{it.x<.49f&&it.y in .72f.. .79f&&it.text.trim()=="00:05:00"}
        val stake=labels.filter{it.x>.51f&&it.y in .72f.. .79f}.mapNotNull{stakeCents(it.text)}.distinct().singleOrNull()
        val m5=labels.any{it.x>.65f&&it.y in .20f.. .69f&&it.text.trim().equals("M5",true)}
        // Broker chart clock, not the trade or candle countdown.
        val clock=labels.filter{it.x<.48f&&it.y in .17f.. .23f}.mapNotNull{
            Regex("""^([01]\d|2[0-3]):([0-5]\d):([0-5]\d)\s+UTC([+-]\d{1,2})$""").matchEntire(it.text.trim())
        }.map{m->m.groupValues[4]+":"+((m.groupValues[1].toInt()*60+m.groupValues[2].toInt())/5)}.distinct().singleOrNull()
        val candleId=clock?.takeIf{m5&&duration}
        return BrokerView(Frame(at,account,screen,position,selected,payout,candleId=candleId,fiveMinute=m5&&duration,stakeCents=stake),selectors.map{it.id}.toSet(),emptyMap(),
            "CONT: "+account+" · POZIȚII: "+position+" · GRAFIC: "+(selected?:"?")+" · PAYOUT: "+(payout?.toString()?:"?"),buyIds,sellIds)
    }
}
