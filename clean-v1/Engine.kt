package scalpatlas.clean

// Pure controller: no Android, OCR, money ladder, or legacy dependencies.
enum class Account { DEMO, REAL, UNKNOWN }
enum class Position { FREE, ACTIVE, UNKNOWN }
enum class Colour { GREEN, RED, UNKNOWN }
enum class Screen { CHART, CURRENCIES, UNKNOWN }
enum class Side { BUY, SELL }
data class Quote(val pair:String,val payout:Int)
data class Frame(
    val at:Long,val account:Account,val screen:Screen,val position:Position,
    val pair:String?=null,val payout:Int?=null,
    val quotes:List<Quote> = emptyList(),val previous:Colour=Colour.UNKNOWN,
    val current:Colour=Colour.UNKNOWN,val candleId:String?=null,
    val fiveMinute:Boolean=false,
    val listCanScrollForward:Boolean=false,val listCanScrollBackward:Boolean=false,
    val stakeCents:Long?=null,val opticalAt:Long?=null
)
sealed interface Action {
    object OpenCurrencies:Action
    data class Select(val pair:String):Action
    data class ScrollCurrencies(val forward:Boolean):Action
    data class Order(val pair:String,val side:Side,val candleId:String):Action
}
data class Output(val seconds:Int?,val status:String,val action:Action?=null)
class Engine {
    private var stopped=false
    private var lastFrame=-1L
    private var pair:String?=null
    private var deadline:Long?=null
    // Independent read-only verification countdown, never an action permission.
    private var verificationDeadline:Long?=null
    private var verificationPair:String?=null
    private fun resetVerification(){verificationDeadline=null;verificationPair=null}
    private var pending:Action?=null
    private var pendingAt=0L
    private var blocked=false
    private var orderAt:Long?=null
    private var seenActive=false
    private var clearSince:Long?=null
    private var signal:Triple<String,Side,String>?=null
    private var signalAt=0L
    private var signalStake:Long?=null
    fun orderLocked()=orderAt!=null
    fun orderWasSeen()=seenActive
    // Restart conservatively: count five minutes from restart, not from an untrusted wall clock.
    fun restoreOrderLock(now:Long,confirmedActive:Boolean){orderAt=now;seenActive=confirmedActive;clearSince=null;pending=null;signal=null;resetVerification()}
    private val used=mutableSetOf<Pair<String,String>>()
    private val visited=linkedSetOf<String>()
    private val views=mutableSetOf<Pair<Boolean,List<Quote>>>()
    private var scrollForward=true
    private var reversed=false
    private var beforeScroll:List<Quote> = emptyList()
    private fun resetSweep(){views.clear();scrollForward=true;reversed=false;beforeScroll=emptyList()}
    private val dwell=60_000L
    private val selection=2_000L
    private val maxAge=2_000L
    private fun seconds(now:Long):Int?=deadline?.let{((it-now).coerceAtLeast(0L)+999)/1000L}?.toInt()
    private fun out(now:Long,status:String,action:Action?=null)=Output(
        if(orderAt!=null) null else seconds(now),status,action)
    private fun send(now:Long,action:Action):Output {
        pending=action;pendingAt=now
        return out(now,"COMANDĂ EMISĂ · AȘTEPT CONFIRMAREA",action)
    }
    // No action is produced by tick. UI may call it at any frequency.
    private fun verification(now:Long)=Output(verificationDeadline?.let{((it-now).coerceAtLeast(0L)+999)/1000L}?.toInt(),"VERIFIC POZIȚII · FĂRĂ ROTAȚIE")
    fun tick(now:Long):Output=if(verificationDeadline!=null && !stopped && orderAt==null)verification(now) else out(now,when{
        stopped->"OPRIT · REAL"
        orderAt!=null->"PAUZĂ · TRADE"
        blocked->"OPRIT · ACȚIUNE NECONFIRMATĂ"
        pending!=null->"AȘTEPT CONFIRMAREA"
        deadline==null->"AȘTEPT PERECHEA"
        seconds(now)==0->"AȘTEPT SCHIMBAREA"
        else->"ROTAȚIE"
    })
    // A driver rejection must not be confused with successful execution.
    fun rejectedBeforeOrderDispatch(action:Action.Order){
        if(pending==action&&!seenActive){orderAt=null;pending=null;clearSince=null;signal=null;blocked=true}
    }
    fun rejected(action:Action){
        if(pending==action){pending=null;blocked=true;signal=null}
    }
    fun observe(f:Frame,now:Long,auto:Boolean):Output{
        if(f.account==Account.REAL){stopped=true;pending=null;signal=null;resetVerification()}
        if(stopped)return out(now,"OPRIT · REAL")
        if(f.at<=lastFrame || now-f.at !in 0L..maxAge)return out(now,"CADRU EXPIRAT")
        lastFrame=f.at
        if(f.account!=Account.DEMO){signal=null;resetVerification();return Output(null,"QT DEMO NECONFIRMAT")}
        // Positive position evidence always takes precedence over navigation.
        if(f.position==Position.ACTIVE){
            resetVerification()
            if(orderAt==null)orderAt=now
            seenActive=true;clearSince=null;signal=null
            if(pending is Action.Order)pending=null
            return out(now,"PAUZĂ · TRADE ACTIV")
        }
        if(orderAt!=null){
            if(f.position!=Position.FREE || f.screen!=Screen.CHART){clearSince=null;return out(now,"PAUZĂ · VERIFIC TRADE")}
            if(!seenActive)return out(now,"OPRIT · ORDIN NECONFIRMAT")
            if(clearSince==null)clearSince=f.at
            if(now-orderAt!!<300_000L || f.at-clearSince!!<1_500L)
                return out(now,"PAUZĂ · VERIFIC ÎNCHIDEREA")
            orderAt=null;seenActive=false;clearSince=null;pending=null;deadline=null;signal=null
        }
        if(f.position!=Position.FREE){
            signal=null
            if(pending==null && !blocked && f.screen==Screen.CHART && !f.pair.isNullOrBlank() && f.payout==92){
                // Show a real 60 s observation timer at START, even if broker
                // position evidence is unavailable. At zero hold, do not rotate.
                deadline=null
                if(verificationDeadline==null || verificationPair!=f.pair){
                    verificationPair=f.pair;verificationDeadline=now+dwell
                }
                return verification(now)
            }
            resetVerification()
            return Output(null,"POZIȚII NECONFIRMATE")
        }
        resetVerification()
        if(blocked)return out(now,"OPRIT · ACȚIUNE NECONFIRMATĂ")
        when(val p=pending){
            Action.OpenCurrencies->{
                if(f.screen==Screen.CURRENCIES){pending=null}
                else if(now-pendingAt>=selection){pending=null;blocked=true;return out(now,"LISTA NU S-A DESCHIS")}
                else return out(now,"AȘTEPT LISTA")
            }
            is Action.Select->{
                if(f.screen==Screen.CHART && f.pair==p.pair && f.payout==92){
                    pair=p.pair;deadline=now+dwell;visited.add(p.pair);pending=null;signal=null;resetSweep()
                    return out(now,"PERECHE CONFIRMATĂ")
                }
                if(now-pendingAt>=selection){pending=null;blocked=true;return out(now,"PERECHE NECONFIRMATĂ")}
                return out(now,"AȘTEPT PERECHEA")
            }
            is Action.ScrollCurrencies->{
                if(f.screen==Screen.CURRENCIES && f.quotes.isNotEmpty() && f.quotes!=beforeScroll){
                    pending=null
                }else if(now-pendingAt>=selection){
                    pending=null;blocked=true;return out(now,"DERULARE NECONFIRMATĂ")
                }else return out(now,"AȘTEPT LISTA DERULATĂ")
            }
            is Action.Order->return out(now,"AȘTEPT ORDINUL")
            null->{}
        }
        if(f.screen==Screen.CURRENCIES){
            signal=null
            if(visited.size>=10){visited.clear();pair?.let{visited.add(it)}}
            val eligible=f.quotes.groupBy{it.pair}.values
                .filter{group->group.isNotEmpty() && group.all{it.payout==92}}
                .map{it.first()}.firstOrNull{it.pair.isNotBlank() && it.pair!=pair && it.pair !in visited}
            if(eligible!=null)return send(now,Action.Select(eligible.pair))
            if(f.quotes.isEmpty())return out(now,"RÂNDURI NECITITE")
            fun possible(forward:Boolean)=if(forward)f.listCanScrollForward else f.listCanScrollBackward
            if(!possible(scrollForward) || (scrollForward to f.quotes) in views){
                if(reversed)return out(now,"NICIO PERECHE NOUĂ 92%")
                reversed=true;scrollForward=!scrollForward
            }
            if(!possible(scrollForward) || !views.add(scrollForward to f.quotes))
                return out(now,"NICIO PERECHE NOUĂ 92%")
            beforeScroll=f.quotes.toList()
            return send(now,Action.ScrollCurrencies(scrollForward))
        }
        if(f.screen!=Screen.CHART || f.pair.isNullOrBlank() || f.payout==null){
            signal=null;return out(now,"GRAFIC NECONFIRMAT")
        }
        if(f.pair!=pair || deadline==null){
            pair=f.pair;deadline=if(f.payout==92)now+dwell else now;signal=null;resetSweep()
            if(f.payout==92)visited.add(f.pair)
        }
        if(f.payout!=92 || seconds(now)==0){signal=null;return send(now,Action.OpenCurrencies)}
        if(!auto || !f.fiveMinute || f.candleId.isNullOrBlank() || (f.stakeCents?:0L)<=0L ||
            f.opticalAt==null || now-f.opticalAt !in 0L..maxAge ||
            f.previous==Colour.UNKNOWN || f.previous!=f.current){
            signal=null;return out(now,"ROTAȚIE")
        }
        val side=if(f.current==Colour.GREEN)Side.BUY else Side.SELL
        val candidate=Triple(f.pair,side,f.candleId)
        if(candidate!=signal || signalStake!=f.stakeCents || f.opticalAt-signalAt>5_000L){
            signal=candidate;signalAt=f.opticalAt;signalStake=f.stakeCents;return out(now,"CONFIRM CULORILE")
        }
        if(f.opticalAt-signalAt<1_500L || (f.pair to f.candleId) in used)return out(now,"ROTAȚIE")
        used.add(f.pair to f.candleId)
        orderAt=now;seenActive=false;signal=null
        return send(now,Action.Order(f.pair,side,f.candleId))
    }
}
