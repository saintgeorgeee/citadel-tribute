package it.cov;

public class TimesTest {
    static void check(String track,String row,String expected){
        Times t=new Times();
        t.accept("--- SaintGeorgee times for "+track+" ---");
        t.accept("Time frame: [Lifetime]\nShow: [Everyone's times], Sort by: [Fastest]\nYour position: None");
        if(!java.util.Objects.equals(t.accept(" 七1 七丅 | "+row+" §l§o||§r Sheepflub6 [id]"),expected))throw new AssertionError(row);
    }
    static void require(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args){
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
        p.reset(12345);require(!p.manual(12346));require(p.request(13345));p.result("Sheepflub6");
        require(p.complete&&p.start==0&&!p.request(300000));
        require(p.manual(14000)&&p.start==29000);
        require(!p.manual(15000)&&p.start==29000);
        p.reset(90000);require(!p.manual(90001));require(p.request(91000));p.result(null);require(!p.manual(92000));
        require(p.request(300000));p.result("Sheepflub6");require(p.start==0);
        for(long join:new long[]{11000,150000,288000}){
            p.reset(join);require(p.request(join+1000));p.result("");
            require(!p.manual(join+2000));
            require(!p.request(299999)&&p.request(300010));p.result("");
            require(p.request(600000+join%811));p.result("Sheepflub6");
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
        p.reset(599500);require(!p.manual(599600));require(p.request(600500));p.result("Sheepflub6");require(p.start==0);
    }
}
