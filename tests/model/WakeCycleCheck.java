package jp.haruomi.space;

public final class WakeCycleCheck {
    private static void check(boolean ok){
        if(!ok)throw new AssertionError("Unexpected wake transition");
    }
    public static void main(String[] args){
        WakeCycle c=new WakeCycle();
        check(c.wake(true,true,false)==0&&c.sleep(false,false)==0);
        long home=c.sleep(true,false);
        check(home!=0&&c.sleep(true,false)==0);
        check(c.claim(home)&&!c.claim(home)&&c.wake(true,true,false)==0);
        long service=c.sleep(true,false);
        check(service!=home&&c.wake(true,true,false)==service);
        check(c.wake(true,true,false)==0&&!c.claim(home)&&c.claim(service)&&!c.claim(service));
        check(c.sleep(true,true)==0&&c.wake(true,true,false)==0);
        long disabled=c.sleep(true,false);
        check(c.wake(false,true,false)==0&&!c.claim(disabled));
        long unlocked=c.sleep(true,false);
        check(c.wake(true,false,false)==0&&!c.claim(unlocked));
        long old=c.sleep(true,false);
        c.clear();
        check(!c.claim(old)&&c.wake(true,true,false)==0);
        long late=c.sleep(true,false);
        check(c.wake(true,true,false)==late);
        long next=c.sleep(true,false);
        check(!c.claim(late)&&c.claim(next));
        c.clear();
        check(c.sleep(false,false)==0&&c.wake(true,true,false)==0&&!c.claim(0));
        System.out.println("Wake dispatch, service handoff, retry, authentication and stale start checks passed");
    }
}
