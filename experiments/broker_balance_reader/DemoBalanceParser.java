package com.scalpatlas.balancereader;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.*;
public final class DemoBalanceParser {
    private static final Pattern DEMO=Pattern.compile("(?i)^QT\\s+Demo(?:\\s+USD)?\\s*$");
    private static final Pattern INLINE=Pattern.compile("(?i)^QT\\s+Demo(?:\\s+USD)?\\s*[:\\-]?\\s*(.+)$");
    private static final Pattern REAL=Pattern.compile("(?i)\\bQT\\s+Real\\b");
    private static final Pattern USD=Pattern.compile("(?i)^(?:USD\\s*|\\$\\s*)?([0-9][0-9., ]*[.,][0-9]{2})(?:\\s*USD)?$");
    private static String normalize(String s) { return s.replace('\u00a0',' ').replace('\u202f',' ').trim(); }
    private static BigDecimal amount(String s, boolean usdLabel) {
        s=normalize(s);
        if (!usdLabel && !s.toUpperCase(Locale.ROOT).contains("USD") && !s.startsWith("$")) return null;
        Matcher m=USD.matcher(s);
        if(!m.matches()) return null;
        String raw=m.group(1).trim();
        int decimal=Math.max(raw.lastIndexOf('.'),raw.lastIndexOf(','));
        String whole=raw.substring(0,decimal);
        if (!whole.matches("[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,3}(?:\\.[0-9]{3})+|[0-9]{1,3}(?: [0-9]{3})+")) return null;
        if(whole.indexOf(raw.charAt(decimal))>=0) return null;
        try { return new BigDecimal(whole.replaceAll("[., ]","")+"."+raw.substring(decimal+1)); }
        catch(NumberFormatException e) { return null; }
    }
    public static BigDecimal read(List<String> labels) {
        Set<BigDecimal> values=new HashSet<>();
        for(String s:labels) if(REAL.matcher(s).find()) return null;
        for(int i=0;i<labels.size();i++){
            String label=normalize(labels.get(i));
            if(DEMO.matcher(label).matches()){
                boolean usd=label.toUpperCase(Locale.ROOT).endsWith("USD");
                int next=i+1;
                if(next<labels.size() && normalize(labels.get(next)).equalsIgnoreCase("USD")) { usd=true; next++; }
                if(next<labels.size()){
                    BigDecimal value=amount(labels.get(next),usd);
                    if(value!=null) values.add(value);
                }
            } else {
                Matcher match=INLINE.matcher(label);
                if(match.matches()){
                    BigDecimal value=amount(match.group(1),label.toUpperCase(Locale.ROOT).contains("USD"));
                    if(value!=null) values.add(value);
                }
            }
        }
        return values.size()==1?values.iterator().next():null;
    }
    private static void test(String expected,String... labels){
        BigDecimal actual=read(Arrays.asList(labels));
        if(expected==null ? actual!=null : actual==null || !expected.equals(actual.toPlainString())) throw new AssertionError(Arrays.toString(labels)+" -> "+actual);
    }
    public static void main(String[] args){
        test("1420.40","QT Demo USD","1.420,40");
        test("1420.40","QT Demo","USD","1,420.40");
        test("100.92","QT Demo USD 100.92");
        test("0.00","QT Demo","$0.00");
        test(null,"QT Real USD","100.00");
        test(null,"QT Demo USD","100.00","QT Real");
        test(null,"QT Demo","100.00");
        test(null,"QT Demo USD","1,2.00");
        test(null,"QT Demo USD","100.00","QT Demo USD","200.00");
        test(null,"Miza","100.00");
        System.out.println("10 parser checks passed");
    }
}
