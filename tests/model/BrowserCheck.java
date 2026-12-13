package jp.haruomi.space;

public final class BrowserCheck {
    private static void expect(boolean value){if(!value)throw new AssertionError();}
    private static String nav(String q){return BrowserAddress.destination(q);}
    public static void main(String[] args){
        expect("https://www.google.com/search?q=Haru+OS+%26+Pad+6".equals(nav("  Haru OS & Pad 6 ")));
        expect(nav("名古屋 天気").startsWith(BrowserAddress.GOOGLE+"%"));
        expect("https://example.com".equals(nav("EXAMPLE.com")));
        expect("https://example.com:8443/a".equals(nav("example.com:8443/a")));
        expect("https://example.com/a%20b?q=123#fragment".equals(nav("http://example.com/a b?q=123#fragment")));
        expect("https://xn--r8jz45g.jp".equals(nav("例え.jp")));
        expect("example.com".equals(BrowserAddress.host("https://example.com/abc")));
        expect(BrowserAddress.safe(nav("https://ja.wikipedia.org/wiki/名古屋市")));
        for(String invalid:new String[]{" ", "javascript:alert(1)", "intent://test", "content://images/1",
            "data:text/plain,hello", "file:///sdcard/item", "https://somebody@example.com/", "https://", "https://foo\\evil.com",
            "https://host.invalid:100000", "HTTPS://name:pwd@host.example/"}){
            expect(!BrowserAddress.safe(invalid));expect(nav(invalid)==null);
        }
        System.out.println("PASS: Google query encoding, HTTPS, IDN, ports, domains and blocked schemes");
    }
}
