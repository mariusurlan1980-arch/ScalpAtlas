package com.scalpatlas.app;

/** Independent account lock. No Android actions, trading state or automatic unlock. */
public final class AccountSession827 {
    public static final int UNKNOWN=0, DEMO=1, REAL=2, BLOCKED=3;
    private static final AccountSession827 SESSION=new AccountSession827();
    public static AccountSession827 shared(){return SESSION;}
    private volatile int mode=UNKNOWN;
    private int candidate=UNKNOWN;
    private long first=-1;
    public synchronized void begin(){mode=UNKNOWN;candidate=UNKNOWN;first=-1;}
    public synchronized void end(){mode=BLOCKED;candidate=UNKNOWN;first=-1;}
    public int mode(){return mode;}

    /** Only the foreground monitor can establish the initial mode, on two reads. */
    public synchronized int observe(int visible,long tick){
        if(mode==BLOCKED)return mode;
        if(mode!=UNKNOWN){check(visible);return mode;}
        if(visible!=DEMO&&visible!=REAL){candidate=UNKNOWN;first=-1;return mode;}
        if(visible!=candidate||first<0||tick<first||tick-first>3000){
            candidate=visible;first=tick;return mode;
        }
        if(tick-first>=500)mode=visible;
        return mode;
    }
    /** A contradictory confirmed account permanently ends the current session. */
    public synchronized int check(int visible){
        if((mode==DEMO||mode==REAL)&&(visible==DEMO||visible==REAL)&&visible!=mode)
            mode=BLOCKED;
        return mode;
    }
    /** Unknown or ambiguous UI never authorizes an action or establishes a mode. */
    public synchronized boolean allows(int expected,int visible){
        check(visible);
        return (expected==DEMO||expected==REAL)&&mode==expected&&visible==expected;
    }
}
