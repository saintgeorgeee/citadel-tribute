package it.cov;

// Only an observed transition from checkpoints to a finish can start automatic travel.
final class Premiere {
    static final long PERIOD=300_000, LEAD=15_000;
    // Leave at least four seconds for a three-second opt-out before automatic loading.
    static final long RETRY=5000, LAST_SYNC=LEAD-7000;
    boolean armed,complete;
    long retryAt;
    long next,slot,start;
    void reset(long now){
        reset(now,false);
    }
    void reset(long now,boolean confirmed){
        armed=false;
        complete=confirmed;
        slot=start=retryAt=0;
        next=now+1000;
    }
    boolean request(long now){
        if(complete)return false;
        if(now>=next){
            long boundary=now/PERIOD*PERIOD;
            slot=armed && now-boundary<=LAST_SYNC ? boundary : 0;
            next=boundary+PERIOD;
            retryAt=now+RETRY;
            return true;
        }
        if(retryAt==0||now<retryAt)return false;
        retryAt=0;
        // Never retry across the next poll or assign a new starting time.
        return next-now>=RETRY && (slot==0 || now-slot<=LAST_SYNC);
    }
    void result(String row,long received){
        if(complete||row==null)return;
        retryAt=0;
        if(row.isEmpty()){armed=true;return;}
        complete=true;
        if(armed&&slot!=0&&start==0&&received>=slot&&received-slot<=LAST_SYNC)start=slot+LEAD;
    }
    boolean manual(long now){
        if(!complete||start!=0)return false;
        start=now+LEAD;
        return true;
    }
}
