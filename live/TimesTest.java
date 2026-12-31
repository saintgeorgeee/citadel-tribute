package it.cov;

public class TimesTest {
    static void check(String track,String row,String expected){
        Times t=new Times();
        t.accept("--- SaintGeorgee times for "+track+" ---");
        t.accept("Time frame: [Lifetime]\nShow: [Everyone's times], Sort by: [Fastest]\nYour position: None");
        if(!java.util.Objects.equals(t.accept(" 七1 七丅 | "+row+" §l§o||§r Sheepflub6 [id]"),expected))throw new AssertionError(row);
    }
    static void require(boolean condition){if(!condition)throw new AssertionError();}
    static String leaderboard(String first){
        Times parser=new Times();
        parser.accept("--- SaintGeorgee times for CitadelOfVoid ---");
        parser.accept("Time frame: [Lifetime]\nShow: [Everyone's times], Sort by: [Fastest]\nYour position: 19 with 1 checkpoints in 55.761");
        return parser.accept(first);
    }
    static void synchronizedFinish(){
        String partial=leaderboard(" 七1 七丅 | 93C(1:38:57.970) §l§o||§r Sheepflub6");
        String finish=leaderboard(" 七1 七丅 | 1:58:02.945'七丄 §l§o||§r Sheepflub6 [id]");
        require("".equals(partial) && "Sheepflub6".equals(finish));
        long slot=1_800_000L;
        for(int lag=0;lag<=Premiere.LAST_SYNC;lag++){
            Premiere client=new Premiere();
            long join=slot-120000+lag;
            client.reset(join);
            require(client.request(join+1000));
            client.result(partial,join+1100);
            require(!client.complete && client.start==0 && !client.request(slot-1));
            require(client.request(slot+lag));
            client.result(finish,slot+lag);
            require(client.start==slot+15000 && !client.request(slot+Premiere.PERIOD));
        }
        Premiere retry=new Premiere();
        retry.reset(slot-120000);
        require(retry.request(slot-119000));
        require(!retry.request(slot-114001) && retry.request(slot-114000));
        require(!retry.request(slot-109000));
        retry.result(partial,slot-108999);
        require(retry.request(slot+100));
        require(!retry.request(slot+5099) && retry.request(slot+5100));
        retry.result(finish,slot+7000);
        require(retry.start==slot+15000 && !retry.request(slot+300000));
        // A missed initial observation must never trigger travel for a late join.
        retry.reset(slot-2000);
        require(retry.request(slot-1000) && retry.request(slot));
        retry.result(finish,slot+10);
        require(retry.complete && retry.start==0);
        // Missing the shared window must not launch a separate automatic showing.
        Premiere late=new Premiere();
        late.reset(slot-120000);
        require(late.request(slot-119000));
        late.result(partial,slot-118900);
        require(late.request(slot+2000));
        late.result(finish,slot+8001);
        require(late.complete && late.start==0 && late.manual(slot+9000));
    }
    public static void main(String[] args){
        synchronizedFinish();
        check("CitadelOfVoid","93C(1:38:57.970)","");
        check("CitadelOfVoidFloor08","1:38:57.970",null);
        check("SteepleOfCheeseBurger","9:58.655'七丄",null);
        check("CitadelOfVoid","1:38:57.970'七丄","Sheepflub6");
        check("CitadelOfVoid","17:26.572","Sheepflub6");
        check("CitadelOfVoid","unknown",null);
        require(Times.footer("--- page 1 of 2 >>> ---"));
        require(Times.footer("--- page 1 of 1 ---"));
        require(Times.footer("--- <<< page 2 of 3 >>> ---"));
        require(Times.footer(" §a--- page 1 of 2 §e» §a--- "));
        require(!Times.footer("Steve » --- page 1 of 2 >>> ---"));
        require(!Times.footer("--- SaintGeorgee times for CitadelOfVoid ---"));
        Premiere p=new Premiere();
        p.reset(12345);require(!p.manual(12346));require(p.request(13345));p.result("Sheepflub6",13400);
        require(p.complete&&p.start==0&&!p.request(300000));
        require(p.manual(14000)&&p.start==29000);
        require(!p.manual(15000)&&p.start==29000);
        p.reset(90000);require(!p.manual(90001));require(p.request(91000));p.result(null,91010);require(!p.manual(92000));
        require(p.request(300000));p.result("Sheepflub6",300100);require(p.start==0);
        for(long join:new long[]{11000,150000,288000}){
            p.reset(join);require(p.request(join+1000));p.result("",join+1100);
            require(!p.manual(join+2000));
            require(!p.request(299999)&&p.request(300010));p.result("",300020);
            require(p.request(600000+join%811));p.result("Sheepflub6",601000);
            require(!p.manual(603000));
            require(p.start==615000&&!p.request(900000));
        }
        // A saved finish survives reconnects and leaves only manual playback.
        p.reset(900000,true);
        require(p.complete && !p.armed && p.start==0);
        require(!p.request(901000) && !p.request(1200000));
        require(p.manual(1200001) && p.start==1215001);
        p.reset(1500000,true);
        require(p.start==0 && !p.request(1800000) && p.manual(1800000));
        p.reset(599500);require(!p.manual(599600));require(p.request(600500));p.result("Sheepflub6",601000);require(p.start==0);
    }
}
