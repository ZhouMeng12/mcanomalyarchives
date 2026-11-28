package net.mcreator.mcanomalyarchives.dialogue;

import java.util.*;

/** Unicode-aware visible prefixes, shared by bubbles, story pages and tests. */
public final class DialogueText {
    private final String text;
    private final int[] ends;
    public DialogueText(String text){
        this.text=text;
        var matcher=java.util.regex.Pattern.compile("\\X").matcher(text);
        List<Integer> offsets=new ArrayList<>();boolean formatting=false;
        while(matcher.find()){
            if(formatting){formatting=false;continue;}
            if(matcher.group().equals("§")){formatting=true;continue;}
            offsets.add(matcher.end());
        }
        ends=offsets.stream().mapToInt(Integer::intValue).toArray();
    }
    public int length(){return ends.length;}
    public String prefix(int count){return count>=ends.length?text:count<=0?"":text.substring(0,ends[count-1]);}
    public int countAt(long elapsed,int charsPerSecond){return (int)Math.min(ends.length,Math.max(0,elapsed)*Math.max(1,charsPerSecond)/1000);}
}
