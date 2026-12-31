package it.cov;

// Only an observed transition from checkpoints to a finish can start automatic travel.
final class Premiere {
    static final long TICKS=6000, TICK_MS=50, PERIOD=TICKS*TICK_MS, LEAD=15_000;
    // BoatLabs world age at the observed 23:30 legacy poll was 2,418,188,447.
    // Only the world clock needs this offset. The wall fallback already aligns.
    static final long OFFSET=2447;
    // Leave at least four seconds for a three-second opt-out before automatic loading.
    static final long RETRY=5000, LAST_SYNC=LEAD-7000;
    // Convert a shared boundary to a local monotonic deadline once. A later
    // dimension change, wall clock adjustment or lag spike cannot move it.
    private static final long ORIGIN=System.nanoTime();
    static long now(){return PERIOD+(System.nanoTime()-ORIGIN)/1_000_000L;}
    private long previousTick, advancedAt, nextBoundary;
    private boolean initial, usingWorld;
    boolean armed,complete;
    long retryAt;
    long next,slot,start;
    void reset(long now){
        reset(now,false);
    }
    void reset(long now,boolean confirmed){
        initial=true;
        previousTick=-1;
        advancedAt=now;
        nextBoundary=0;
        usingWorld=false;
        armed=false;
        complete=confirmed;
        slot=start=retryAt=0;
        next=now+1000;
    }
    boolean request(long now,long age,long wall){
        if(complete)return false;
        long previous=previousTick;
        if(age!=previous)advancedAt=now;
        previousTick=age;
        boolean world=age>0 && now-advancedAt<10000;
        long phase=world ? (age-OFFSET)*TICK_MS : wall;
        long boundary=Math.floorDiv(phase,PERIOD)*PERIOD;
        long elapsed=phase-boundary;
        if(initial && now<next)return false;
        // Rebase on world resets and clock-source changes. Never replay a
        // boundary just because a time update corrected a few ticks backwards.
        boolean changed=!initial && (world!=usingWorld ||
            (world && previous-age>40) || boundary<nextBoundary-2*PERIOD);
        if(changed){
            nextBoundary=boundary+PERIOD;
            usingWorld=world;
        }
        next=now+PERIOD-elapsed;
        if(initial || boundary>=nextBoundary){
            slot=!initial&&armed&&elapsed<=LAST_SYNC ? now-elapsed : 0;
            initial=false;
            usingWorld=world;
            nextBoundary=boundary+PERIOD;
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
