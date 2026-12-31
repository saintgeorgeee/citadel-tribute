package it.cov;
import java.util.regex.Pattern;

// Consume only the first entry in the lifetime, fastest, public leaderboard.
final class Times {
    static final Pattern FULL=Pattern.compile("^(?:七)?1 *(?:七丅 *)?\\|\\s*((?:[0-9]+:){0,2}[0-9]{1,2}\\.[0-9]{3})(?:'七丄)?\\s*\\|\\|\\s*([a-zA-Z0-9_]{1,16})(?: +\\[id\\])? *$");
    static final Pattern PARTIAL=Pattern.compile("^(?:七)?1 *(?:七丅 *)?\\|\\s*[0-9]+C\\((?:[0-9]+:){0,2}[0-9]{1,2}\\.[0-9]{3}\\)\\s*\\|\\|\\s*[a-zA-Z0-9_]{1,16}(?: +\\[id\\])? *$");
    private static final Pattern FOOTER=Pattern.compile(
        "(?U)---\\s+(?:(?:<<<|«)\\s+)?page\\s+[0-9]+\\s+of\\s+[0-9]+\\s+(?:(?:>>>|»)\\s+)?---");
    static boolean footer(String text){
        return FOOTER.matcher(text.replaceAll("§.","").strip()).matches();
    }
    int step;
    String accept(String text){
        for(String line:text.replaceAll("§.","").split("\\R")){
            String s=line.strip();
            if(s.matches("--- [a-zA-Z0-9_]{1,16} times for CitadelOfVoid ---"))step=1;
            else if(step==1&&s.equals("Time frame: [Lifetime]"))step=2;
            else if(step==2&&s.equals("Show: [Everyone's times], Sort by: [Fastest]"))step=3;
            else if(step==3&&s.startsWith("Your position:"))step=4;
            else{
                var row=FULL.matcher(s);
                boolean hit=step==4&&row.matches();
                boolean partial=step==4&&PARTIAL.matcher(s).matches();
                step=0;
                if(hit)return row.group(2);
                if(partial)return "";
            }
        }
        return null;
    }
}
