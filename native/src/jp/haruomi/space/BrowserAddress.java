package jp.haruomi.space;

import java.net.*;
import java.util.Locale;

/** One address field for web navigation and deliberate Google searches. */
final class BrowserAddress {
    static final String GOOGLE="https://www.google.com/search?q=";
    static String destination(String input){
        String text=input==null?"":input.trim();
        if(text.isEmpty()||text.length()>8192)return null;
        if(text.matches("(?is)^[a-z][a-z0-9+.-]*:.*")&&!text.matches("(?i)^https?://.*")
            &&!text.matches("[a-zA-Z0-9.-]+[.][a-zA-Z]{2,}:[0-9]+(/.*)?"))return null;
        boolean scheme=text.matches("(?i)^https?://.*");
        if(scheme||(!text.matches("(?s).*\\s.*")&&text.contains(".")&&!text.contains("@"))){
            String path=text.replaceFirst("(?i)^https?://","");
            int split=path.length();
            for(char c:new char[]{'/','?','#'}){int i=path.indexOf(c);if(i>=0)split=Math.min(split,i);}
            try{
                String authority=path.substring(0,split);
                if(authority.contains("@")||authority.contains("\\")||authority.contains("%"))return null;
                int colon=authority.indexOf(':');
                String port=colon<0?"":authority.substring(colon);
                String site=colon<0?authority:authority.substring(0,colon);
                String host=IDN.toASCII(site,IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);
                if(scheme||host.matches("(?i).+\\.[a-z]{2,63}|.+\\.xn--[a-z0-9-]+|[0-9.]+")){
                    String url=new URI("https://"+host+port+path.substring(split).replace(" ","%20")).toASCIIString();
                    if(safe(url))return url;
                }
            }catch(Exception ignored){}
            if(scheme)return null;
        }
        try{return GOOGLE+URLEncoder.encode(text,"UTF-8");}catch(Exception ignored){return null;}
    }
    static boolean safe(String url){
        if(url==null||url.length()>32768||url.indexOf('\\')>=0)return false;
        try{
            URI v=new URI(url);
            return "https".equalsIgnoreCase(v.getScheme())&&v.getHost()!=null&&v.getRawUserInfo()==null
                &&v.getPort()<=65535&&v.getPort()!=0;
        }catch(Exception ignored){return false;}
    }
    static String host(String url){
        if(!safe(url))return "";
        return URI.create(url).getHost().toLowerCase(Locale.ROOT);
    }
}
