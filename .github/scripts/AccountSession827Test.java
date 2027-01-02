package com.scalpatlas.app;
public final class AccountSession827Test {
  private static void expect(boolean v,String msg){if(!v)throw new AssertionError(msg);}
  public static void main(String[] args){
    int u=AccountSession827.UNKNOWN,d=AccountSession827.DEMO,r=AccountSession827.REAL,b=AccountSession827.BLOCKED;
    AccountSession827 s=new AccountSession827();
    expect(!s.allows(d,d),"unselected cannot authorize");
    expect(s.observe(d,1000)==u,"first read only");
    expect(s.observe(d,1200)==u,"duplicate/too early");
    expect(s.observe(d,1500)==d,"confirmed Demo");
    expect(s.allows(d,d),"Demo permitted");
    expect(!s.allows(r,d),"Real never permitted on Demo");
    expect(!s.allows(d,u)&&s.mode()==d,"unreadable account denies gestures");
    expect(!s.allows(d,r)&&s.mode()==b,"Real detected on Demo latches");
    expect(!s.allows(d,d)&&s.observe(d,5000)==b,"return does not rearm");
    s.begin();
    expect(s.observe(r,6000)==u&&s.observe(r,6500)==r,"fresh LIVE chooses Real");
    expect(s.allows(r,r)&&!s.allows(d,r),"Real navigation only, no Demo authorization");
    expect(s.observe(d,7000)==b&&!s.allows(r,r),"Demo detected on Real latches");
    s.begin();
    expect(s.observe(d,1000)==u&&s.observe(r,1500)==u&&s.observe(r,2000)==r,"initial mode must be coherent");
    s.end();
    expect(!s.allows(r,r)&&s.mode()==b,"capture ended");
    s.begin();
    expect(s.observe(d,1000)==u&&s.observe(u,1500)==u&&s.observe(d,1600)==u&&s.observe(d,2100)==d,"unknown resets initial evidence");
    System.out.println("PASS SA827 account selection, ambiguity, both switch directions, shutdown and explicit restart (15 scenarios)");
  }
}
